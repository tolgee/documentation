import { gcyAdvanced } from 'tg.baseCommon/shared';
import { getTranslationCell } from 'tg.baseCommon/translations';
import { defineScreenshots, demoProjectUrl } from '../support/defineScreenshots';

const TRANSLATIONS_EN_DE = 'translations?languages=en&languages=de';

defineScreenshots([
  {
    src: '/img/docs/platform/ai-review/rule_dialog.webp',
    viewport: { width: 1280, height: 960 },
    prepare: (data) => {
      cy.visit(demoProjectUrl(data, 'ai/review'));
      gcyAdvanced({ value: 'ai-review-rule-edit', name: 'UI texts' }).click();
      cy.gcy('ai-review-rule-form-existing-info').should('be.visible');
      cy.focused().blur();
    },
  },
  {
    src: '/img/docs/platform/ai-review/playground_review.webp',
    viewport: { width: 1280, height: 1100 },
    prepare: (data) => {
      cy.intercept('POST', '/v2/projects/*/prompts/run', {
        prompt: '',
        result: '',
        score: 90,
        issues: [
          {
            severity: 'minor',
            category: 'terminology',
            message:
              '"Hinzufügen" is more common for adding an item to a list.',
            points: 10,
          },
        ],
        usage: { inputTokens: 830, outputTokens: 80 },
        price: 100,
      });
      cy.visit(
        demoProjectUrl(
          data,
          `${TRANSLATIONS_EN_DE}&aiPlayground=1&promptType=REVIEW`
        )
      );
      getTranslationCell('add-item-add-button', 'de').click();
      cy.gcy('ai-prompt-preview-button').click();
      cy.gcy('ai-prompt-result-review').should('be.visible');
    },
  },
  {
    src: '/img/docs/platform/ai-review/badge_popover.webp',
    viewport: { width: 1280, height: 720 },
    prepare: (data) => {
      cy.visit(
        demoProjectUrl(data, `${TRANSLATIONS_EN_DE}&search=send-via-email`)
      );
      cy.gcy('translations-cell-ai-review-button').click();
      cy.gcy('ai-review-popover').should('be.visible');
    },
  },
]);
