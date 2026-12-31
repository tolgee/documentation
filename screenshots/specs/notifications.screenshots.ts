import { HOST, defineScreenshots } from '../support/defineScreenshots';

defineScreenshots(
  [
    {
      src: '/img/docs/platform/notifications/notifications_popup.webp',
      clip: 'notifications-list',
      prepare: () => {
        cy.visit(`${HOST}/projects`);
        cy.gcy('notifications-button').click();
        cy.gcy('notifications-work-item').should('have.length', 5);
        cy.gcy('notifications-comment-item').should('be.visible');
      },
    },
    {
      src: '/img/docs/platform/notifications/notifications_settings.webp',
      viewport: { width: 1512, height: 960 },
      prepare: () => {
        cy.visit(`${HOST}/account/notifications`);
        cy.gcy('notifications-summary-frequency').should('be.visible');
        cy.gcy('notifications-projects-table').should('be.visible');
      },
    },
    {
      src: '/img/docs/platform/notifications/project_notifications_dialog.webp',
      viewport: { width: 1100, height: 800 },
      prepare: () => {
        cy.visit(`${HOST}/account/notifications`);
        cy.gcy('notifications-project-settings-button').first().click();
        cy.gcy('notifications-project-dialog-save').should('be.visible');
      },
    },
  ],
  { dataset: 'docs-notifications' }
);
