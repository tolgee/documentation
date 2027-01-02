import { setProperty } from 'tg.baseCommon/apiCalls/common';
import { gcyAdvanced } from 'tg.baseCommon/shared';
import {
  defineScreenshots,
  demoProjectUrl,
  highlightElement,
} from '../support/defineScreenshots';
import { TestDataStandardResponse } from 'tg.baseCommon/apiCalls/testData/generator';

const WEB_APP = 'what-to-pack/web-app';
const MOBILE_APP = 'what-to-pack/mobile-app';
const WEBSITE = 'what-to-pack/website';

function setGitHubApp(value: string | null) {
  ['appId', 'appSlug', 'privateKey', 'clientId', 'clientSecret'].forEach(
    (name) => setProperty(`git.github.${name}`, value)
  );
}

before(() => setGitHubApp('docs'));
after(() => setGitHubApp(null));

/** The state of the branches comes from the example data, so the provider is not asked about it. */
function openGitTab(data: TestDataStandardResponse) {
  cy.intercept('POST', '**/git-repositories/check*', { statusCode: 200 });
  cy.visit(demoProjectUrl(data, 'developer/git'));
  cy.gcy('git-repository-card').should('have.length', 2);
}

const repositoryCard = (name: string) =>
  gcyAdvanced({ value: 'git-repository-card', name });

defineScreenshots([
  {
    src: '/img/docs/platform/git-integration/repositories.webp',
    prepare: openGitTab,
  },
  {
    src: '/img/docs/platform/git-integration/choose-provider.webp',
    prepare: (data) => {
      openGitTab(data);
      cy.gcy('git-connect-another-button').click();
      cy.gcy('git-connect-provider-installed').should('be.visible');
    },
  },
  {
    src: '/img/docs/platform/git-integration/connect-repository.webp',
    viewport: { width: 1512, height: 1000 },
    prepare: (data) => {
      openGitTab(data);
      // The fake GitHub of the screenshot backend lists no branches.
      cy.intercept('GET', '**/available-repositories/*/branches*', {
        body: [{ name: 'main', isProtected: false }],
      });
      cy.gcy('git-connect-another-button').click();
      cy.gcy('git-connect-github-button').click();
      cy.gcy('git-connect-repository-select').click();
      gcyAdvanced({
        value: 'git-connect-repository-item',
        repository: WEBSITE,
      }).click();
      cy.gcy('git-connect-location-select').should('contain', 'locales/');
      // The path is checked after a pause the frozen clock of the capture never ends.
      cy.tick(1000);
      cy.gcy('git-connect-path-status')
        .should('have.attr', 'data-cy-status')
        .and('not.eq', 'CHECKING');
      cy.focused().blur();
    },
  },
  {
    src: '/img/docs/platform/git-integration/preview.webp',
    viewport: { width: 1512, height: 1000 },
    prepare: (data) => {
      openGitTab(data);
      repositoryCard(WEB_APP).findDcy('git-preview-button').click();
      cy.gcy('git-preview-summary').should('be.visible');
    },
  },
  {
    src: '/img/docs/platform/git-integration/paused.webp',
    prepare: (data) => {
      openGitTab(data);
      highlightElement(repositoryCard(MOBILE_APP));
    },
  },
]);
