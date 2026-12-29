import { defineConfig } from "@playwright/test";

export default defineConfig({
  testDir: "./tests/e2e",
  timeout: 30000,
  use: {
    baseURL: process.env.PLAYGRID_WEB_URL || "http://localhost:3000",
    headless: true,
    channel: process.env.CI ? undefined : "chrome",
  },
});
