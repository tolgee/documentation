package io.tolgee.docs

import io.tolgee.controllers.internal.InternalController
import io.tolgee.development.testDataBuilder.builders.TestDataBuilder
import io.tolgee.ee.component.PublicEnabledFeaturesProvider
import io.tolgee.model.Project
import io.tolgee.model.UserAccount
import io.tolgee.model.notifications.Notification
import io.tolgee.model.notifications.NotificationChannel
import io.tolgee.model.notifications.NotificationType
import io.tolgee.model.notifications.NotificationTypeGroup
import io.tolgee.model.notifications.SummaryFrequency
import io.tolgee.model.notifications.WorkReason
import io.tolgee.model.translation.TranslationComment
import io.tolgee.repository.LlmProviderRepository
import io.tolgee.service.organization.OrganizationService
import io.tolgee.service.project.ProjectHardDeletingService
import io.tolgee.service.project.ProjectService
import jakarta.persistence.EntityManager

@InternalController(["internal/e2e-data/docs-notifications"])
class DocsNotificationsE2eDataController(
  enabledFeaturesProvider: PublicEnabledFeaturesProvider?,
  organizationService: OrganizationService,
  private val entityManager: EntityManager,
  projectService: ProjectService,
  projectHardDeletingService: ProjectHardDeletingService,
  llmProviderRepository: LlmProviderRepository,
) : DocsE2eDataController(
    enabledFeaturesProvider,
    organizationService,
    entityManager,
    projectService,
    projectHardDeletingService,
    llmProviderRepository,
  ) {
  override val testData: TestDataBuilder
    get() = DocsTestData().apply { addNotifications() }.root

  override fun afterTestDataStored(data: TestDataBuilder) {
    super.afterTestDataStored(data)
    addMention()
    entityManager.flush()
    spreadNotificationsOverPastHours()
  }

  private fun DocsTestData.addNotifications() {
    owner.self.summaryFrequency = SummaryFrequency.WEEKLY
    listOf(
      NotificationTypeGroup.NEW_KEYS,
      NotificationTypeGroup.TRANSLATIONS_TO_CHECK,
      NotificationTypeGroup.SUGGESTIONS,
    ).forEach { summaryGroup ->
      owner.addNotificationSetting {
        group = summaryGroup
        channel = NotificationChannel.EMAIL
        enabled = true
      }
    }

    demo.addNotificationProjectSetting(owner.self) {
      self.overrides =
        mapOf(NotificationTypeGroup.COMMENTS.name to mapOf(NotificationChannel.EMAIL.name to true))
    }

    demo.data.translations
      .single { it.self.key.name == "share-button" && it.self.language.tag == "de" }
      .addComment {
        text = MENTION_COMMENT
        author = editor.self
      }

    val reactProject =
      root
        .addProject {
          organizationOwner = organization.self
          name = "My React project"
        }.build {
          addLanguage {
            name = "English"
            tag = "en"
            originalName = "English"
            flagEmoji = "🇬🇧"
          }
        }

    addWork(NotificationType.COMMENT_ADDED, 2, isSeen = true)
    addWork(NotificationType.SUGGESTIONS, 3, isSeen = true)
    addWork(NotificationType.NEW_KEYS, 12)
    addWork(NotificationType.NEW_KEYS, 5, workProject = reactProject.self)
    addWork(
      NotificationType.TRANSLATIONS_TO_CHECK,
      8,
      mapOf(WorkReason.OUTDATED to 5, WorkReason.NOT_REVIEWED to 3),
    )
  }

  // The test data saver refuses notifications linked to a comment, so the mention is stored here.
  private fun addMention() {
    val comment =
      entityManager
        .createQuery("from TranslationComment c where c.text = :text", TranslationComment::class.java)
        .setParameter("text", MENTION_COMMENT)
        .singleResult
    entityManager.persist(
      Notification().apply {
        user = userByName(DocsTestData.OWNER_USERNAME)
        type = NotificationType.COMMENT_MENTION
        project = comment.translation.key.project
        originatingUser = comment.author
        linkedComment = comment
      },
    )
  }

  private fun userByName(username: String) =
    entityManager
      .createQuery("from UserAccount u where u.username = :username", UserAccount::class.java)
      .setParameter("username", username)
      .singleResult

  private fun DocsTestData.addWork(
    workType: NotificationType,
    count: Int,
    reasons: Map<WorkReason, Int>? = null,
    isSeen: Boolean = false,
    workProject: Project = demo.self,
  ) {
    owner.addNotification {
      type = workType
      project = workProject
      number = count
      reasonCounts = reasons?.mapKeys { it.key.name }
      seen = isSeen
    }
  }

  private fun spreadNotificationsOverPastHours() {
    entityManager
      .createNativeQuery(
        """
        update notification n
        set updated_at = n.updated_at - r.n * interval '40 minute',
            started_at = case when n.number > 0 then n.updated_at - interval '1 day' end
        from (
          select id, row_number() over (order by id desc) as n
          from notification
          where user_id = (select id from user_account where username = :owner)
        ) r
        where r.id = n.id
        """,
      ).setParameter("owner", DocsTestData.OWNER_USERNAME)
      .executeUpdate()
  }

  companion object {
    private const val MENTION_COMMENT = "Alice, is \"Teilen\" the right word here?"
  }
}
