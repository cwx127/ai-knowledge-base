import fs from 'node:fs/promises'
import path from 'node:path'
import { fileURLToPath } from 'node:url'
import { launchBrowser, openReadyPage } from './browser-helpers.mjs'

const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..')
const output = path.join(root, 'docs')
await fs.mkdir(output, { recursive: true })

const browser = await launchBrowser()

try {
  const desktop = await browser.newContext({ viewport: { width: 1440, height: 900 }, deviceScaleFactor: 1 })
  const workspacePage = await openReadyPage(desktop)
  await workspacePage.screenshot({ path: path.join(output, 'notegraph-workspace.png') })

  await workspacePage
    .getByRole('navigation', { name: '知识库视图' })
    .getByRole('button', { name: '知识图谱', exact: true })
    .click()
  await workspacePage.locator('.graph-canvas canvas[data-graph-renderer="three"]').waitFor({ state: 'visible', timeout: 15000 })
  await workspacePage.locator('.graph-space-status.settled').waitFor({ state: 'visible', timeout: 15000 })
  await workspacePage.waitForTimeout(700)
  await workspacePage.screenshot({ path: path.join(output, 'notegraph-graph.png') })
  await desktop.close()

  const mobile = await browser.newContext({ viewport: { width: 390, height: 844 }, deviceScaleFactor: 1 })
  const mobilePage = await openReadyPage(mobile)
  await mobilePage.screenshot({ path: path.join(output, 'notegraph-mobile.png') })
  await mobilePage.getByRole('button', { name: '打开侧栏' }).click()
  await mobilePage
    .getByRole('navigation', { name: '知识库视图' })
    .getByRole('button', { name: '知识图谱', exact: true })
    .click()
  await mobilePage.locator('.graph-canvas canvas[data-graph-renderer="three"]').waitFor({ state: 'visible', timeout: 15000 })
  await mobilePage.locator('.graph-space-status.settled').waitFor({ state: 'visible', timeout: 15000 })
  await mobilePage.waitForTimeout(700)
  await mobilePage.screenshot({ path: path.join(output, 'notegraph-graph-mobile.png') })
  await mobile.close()

  console.log(`Screenshots saved to ${output}`)
} finally {
  await browser.close()
}
