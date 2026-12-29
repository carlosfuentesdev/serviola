import {defineConfig} from '@playwright/test';

export default defineConfig({
  testDir: 'pruebas',
  testMatch: '*.navegador.ts',
  fullyParallel: true,
  forbidOnly: true,
  reporter: 'list',
  use: {baseURL: 'http://127.0.0.1:4173/serviola/', locale: 'es-ES', launchOptions: {args: ['--use-angle=swiftshader', '--enable-unsafe-swiftshader']}},
  projects: [
    {name: 'escritorio', use: {viewport: {width: 1280, height: 800}}},
    {name: 'movil', use: {viewport: {width: 360, height: 740}, hasTouch: true, isMobile: true, deviceScaleFactor: 2}},
  ],
  webServer: {command: 'node pruebas/servidor.mjs', url: 'http://127.0.0.1:4173/serviola/', reuseExistingServer: false},
});
