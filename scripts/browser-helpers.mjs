import { chromium } from 'playwright-core'
import fs from 'node:fs'

const edgeCandidates = [
  'C:\\Program Files (x86)\\Microsoft\\Edge\\Application\\msedge.exe',
  'C:\\Program Files\\Microsoft\\Edge\\Application\\msedge.exe',
]

export function findEdge() {
  const executablePath = edgeCandidates.find((candidate) => fs.existsSync(candidate))
  if (!executablePath) throw new Error('Microsoft Edge was not found')
  return executablePath
}

export async function launchBrowser() {
  return chromium.launch({
    executablePath: findEdge(),
    headless: true,
  })
}

export async function openReadyPage(context, url = 'http://localhost:5173/') {
  const page = await context.newPage()
  await page.goto(url, { waitUntil: 'networkidle' })
  await page.locator('.app-loading').waitFor({ state: 'detached', timeout: 10000 })
  return page
}
