package io.tolgee.docs

import io.tolgee.component.demoProject.DemoProjectData
import io.tolgee.constants.Feature
import io.tolgee.controllers.internal.InternalController
import io.tolgee.controllers.internal.e2eData.AbstractE2eDataController
import io.tolgee.data.StandardTestDataResult
import io.tolgee.development.testDataBuilder.CommunityActivityReplayer
import io.tolgee.development.testDataBuilder.builders.TestDataBuilder
import io.tolgee.ee.component.PublicEnabledFeaturesProvider
import io.tolgee.ee.component.gitIntegration.InMemoryGitProvider
import io.tolgee.model.Organization
import io.tolgee.repository.LlmProviderRepository
import io.tolgee.service.organization.OrganizationService
import io.tolgee.service.project.ProjectHardDeletingService
import io.tolgee.service.project.ProjectService
import jakarta.persistence.EntityManager
import tools.jackson.databind.json.JsonMapper

@InternalController(["internal/e2e-data/docs"])
class DocsE2eDataController(
  private val enabledFeaturesProvider: PublicEnabledFeaturesProvider?,
  private val organizationService: OrganizationService,
  private val entityManager: EntityManager,
  private val projectService: ProjectService,
  private val projectHardDeletingService: ProjectHardDeletingService,
  private val llmProviderRepository: LlmProviderRepository,
  /** Present when the backend runs with the fake Git provider, as the screenshot backend does. */
  private val gitProvider: InMemoryGitProvider?,
) : AbstractE2eDataController() {
  override val testData: TestDataBuilder
    get() = DocsTestData().root

  override fun generate(): StandardTestDataResult {
    enabledFeaturesProvider?.forceEnabled = Feature.entries.toSet()
    return super.generate()
  }

  override fun afterTestDataStored(data: TestDataBuilder) {
    val ownerId =
      data.data.userAccounts
        .single { it.self.username == DocsTestData.OWNER_USERNAME }
        .self.id
    val projectIds = data.data.projects.map { it.self.id }
    spreadSuggestionsOverPastDays(projectIds)
    CommunityActivityReplayer.replay(entityManager, projectIds, ownerId)
    seedGitRepositories()
  }

  /**
   * The web app's files have two texts that Tolgee has changed since, so the preview has something
   * to show. The website has translation files for the Connect dialog to find.
   */
  private fun seedGitRepositories() {
    val provider = gitProvider ?: return
    val (webApp, _, website) = DocsTestData.GIT_REPOSITORIES
    val olderTexts = mapOf("share-button" to "Share list", "add-item-input-placeholder" to "Add an item")
    provider.seedBranch(webApp, "main", translationFiles(DocsTestData.APP_TRANSLATION_FILES, olderTexts))
    provider.seedBranch(website, "main", translationFiles("locales/{languageTag}.json", emptyMap()))
  }

  private fun translationFiles(
    template: String,
    olderEnglishTexts: Map<String, String>,
  ): Map<String, String> {
    val json = JsonMapper()
    return DemoProjectData.translations.entries.associate { (tag, texts) ->
      val written = if (tag == "en") texts + olderEnglishTexts else texts
      val lines =
        written.toSortedMap().map { (key, text) ->
          "  ${json.writeValueAsString(key)}: ${json.writeValueAsString(text)}"
        }
      template.replace("{languageTag}", tag) to lines.joinToString(",\n", "{\n", "\n}\n")
    }
  }

  private fun spreadSuggestionsOverPastDays(projectIds: List<Long>) {
    entityManager
      .createNativeQuery(
        """
        update translation_suggestion s
        set created_at = s.created_at - r.n * interval '2 day',
            updated_at = s.updated_at - r.n * interval '2 day'
        from (
          select id, row_number() over (order by id) as n
          from translation_suggestion
          where project_id in (:projectIds)
        ) r
        where r.id = s.id
        """,
      ).setParameter("projectIds", projectIds)
      .executeUpdate()
  }

  override fun cleanup(): Any? {
    val result = super.cleanup()
    enabledFeaturesProvider?.forceEnabled = null
    freeDatasetOrganizationSlugs()
    return result
  }

  private fun freeDatasetOrganizationSlugs() {
    val organizationNames = testData.data.organizations.map { it.self.name }
    entityManager
      .createQuery(
        "from Organization o where o.deletedAt is not null and o.name in :names",
        Organization::class.java,
      ).setParameter("names", organizationNames)
      .resultList
      .forEach {
        projectService.findAllInOrganization(it.id).forEach(projectHardDeletingService::hardDeleteProject)
        llmProviderRepository.deleteAll(llmProviderRepository.getAll(it.id))
        organizationService.deleteHard(it)
      }
  }
}
