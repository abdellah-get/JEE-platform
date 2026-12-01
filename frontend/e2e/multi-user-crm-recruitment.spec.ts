import { expect, test } from "@playwright/test";

import { goSideNav, loginAs } from "./helpers";

const STAMP = Date.now();

test.describe("multi-utilisateurs : droits et isolation", () => {
  test("un membre ne voit pas l’onglet Leads du CRM", async ({ page }) => {
    await loginAs(page, "membre@ensem.jee");

    await goSideNav(page, "/crm");
    await expect(page).toHaveURL(/\/crm$/);
    await expect(page.getByRole("button", { name: "Missions" })).toBeVisible();
    await expect(page.getByRole("button", { name: "Leads", exact: true })).toHaveCount(0);
  });

  test("un membre est renvoyé hors de l’admin recrutement", async ({ page }) => {
    await loginAs(page, "membre@ensem.jee");

    await page.goto("/admin/recruitment");
    await expect(page).toHaveURL(/\/dashboard/);
  });

  test("un bureau et un membre dans deux sessions distinctes restent isolés", async ({
    browser,
  }) => {
    const bureauCtx = await browser.newContext();
    const membreCtx = await browser.newContext();
    try {
      const bureau = await bureauCtx.newPage();
      const membre = await membreCtx.newPage();

      await loginAs(bureau, "bureau@ensem.jee");
      await loginAs(membre, "membre@ensem.jee");

      // Each session keeps its own identity (no shared cookies / tokens).
      await bureau.goto("/profile");
      await membre.goto("/profile");
      await expect(bureau.getByText("bureau@ensem.jee").first()).toBeVisible();
      await expect(membre.getByText("membre@ensem.jee").first()).toBeVisible();
      await expect(membre.getByText("bureau@ensem.jee")).toHaveCount(0);
    } finally {
      await bureauCtx.close();
      await membreCtx.close();
    }
  });
});

test.describe("CRM : édition et liaison projet", () => {
  test("le bureau modifie le statut d’un lead", async ({ page }) => {
    await loginAs(page, "bureau@ensem.jee");
    await goSideNav(page, "/crm");

    const company = `E2E Lead ${STAMP}`;
    await page.getByRole("button", { name: "Leads", exact: true }).click();
    await page.getByLabel("Nouveau lead").fill(company);
    await page.getByRole("button", { name: "Créer" }).click();

    const row = page.locator("li", { hasText: company });
    await expect(row).toBeVisible();
    await row.getByRole("button", { name: "Modifier" }).click();
    await row.getByLabel("Statut").selectOption("QUALIFIED");
    await row.getByRole("button", { name: "Enregistrer" }).click();

    await expect(row.getByText("QUALIFIED", { exact: true })).toBeVisible();
  });

  test("« Lier projet » est inactif sans changement puis lie réellement le projet", async ({
    page,
  }) => {
    await loginAs(page, "bureau@ensem.jee");
    await goSideNav(page, "/crm");

    const title = `E2E Mission ${STAMP}`;
    await page.getByLabel("Nouvelle mission").fill(title);
    await page.getByRole("button", { name: "Créer" }).click();
    await expect(page.getByRole("heading", { name: title })).toBeVisible();

    const linkButton = page.getByRole("button", { name: "Lier projet" });
    await expect(linkButton).toBeDisabled();

    const select = page.getByLabel("Projet interne");
    const optionCount = await select.locator("option").count();
    test.skip(optionCount < 2, "aucun projet seed disponible");

    await select.selectOption({ index: 1 });
    await expect(linkButton).toBeEnabled();
    await linkButton.click();
    await expect(page.getByText("Projet lié.")).toBeVisible();

    await page.reload();
    await expect(page.getByLabel("Projet interne")).not.toHaveValue("");
  });
});
