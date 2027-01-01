import { bootstrapApplication } from '@angular/platform-browser';
import { App } from './app/app';
import { appConfig } from './app/app.config';

bootstrapApplication(App, appConfig).catch((error) => {
  console.error(error);
  document.body.textContent =
    'The login server (Keycloak) is not available. Start the backend, then reload this page.';
});
