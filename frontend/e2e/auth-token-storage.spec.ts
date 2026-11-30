import { expect, test } from "@playwright/test";

import { loginAs } from "./helpers";

test("access JWT n’est pas dans localStorage après login", async ({ page }) => {
  await loginAs(page, "chef@ensem.jee");

  const stored = await page.evaluate(() => ({
    access: localStorage.getItem("jee_access_token"),
    user: localStorage.getItem("jee_user"),
  }));

  expect(stored.access).toBeNull();
  expect(stored.user).toBeTruthy();

  await page.reload();
  await expect(page).toHaveURL(/\/dashboard/);

  const afterReload = await page.evaluate(() =>
    localStorage.getItem("jee_access_token"),
  );
  expect(afterReload).toBeNull();
});

test("deux onglets ouverts simultanément survivent au refresh sans déconnexion croisée", async ({
  context,
  page,
}) => {
  await loginAs(page, "chef@ensem.jee");

  let refreshRequests = 0;
  page.context().on("request", (req) => {
    if (req.url().includes("/api/v1/auth/refresh") && req.method() === "POST") {
      refreshRequests += 1;
    }
  });

  const page2 = await context.newPage();
  await Promise.all([
    page.goto("/dashboard"),
    page2.goto("/projects"),
  ]);

  await expect(page).toHaveURL(/\/dashboard/);
  await expect(page2).toHaveURL(/\/projects/);
  await expect(page.getByRole("heading", { level: 1 })).toBeVisible();
  await expect(page2.getByRole("heading", { level: 1 })).toBeVisible();

  // Cross-tab lock + BroadcastChannel should prevent double-rotation wiping the session
  expect(refreshRequests).toBeLessThanOrEqual(2);

  // Confirm both tabs stay authenticated on subsequent navigation
  await page.reload();
  await expect(page).toHaveURL(/\/dashboard/);
  await page2.reload();
  await expect(page2).toHaveURL(/\/projects/);
  await page2.close();
});
