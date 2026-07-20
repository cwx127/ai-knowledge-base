import { launchBrowser, openReadyPage } from './browser-helpers.mjs'

const browser = await launchBrowser()

try {
  const context = await browser.newContext({ viewport: { width: 1440, height: 900 } })
  const page = await openReadyPage(context)
  const errors = []
  page.on('pageerror', (error) => errors.push(error.message))

  const initialNotes = await page.locator('.note-row').count()
  if (initialNotes !== 6) throw new Error(`Expected 6 demo notes, found ${initialNotes}`)

  await page.getByRole('button', { name: '新建笔记 Ctrl N' }).click()
  await page.getByLabel('笔记标题').fill('烟雾测试笔记')
  await page.getByLabel('Markdown 编辑器').fill('# 烟雾测试笔记\n\n连接到 [[知识图谱]]。 #测试')
  await page.getByText('已保存到本地', { exact: true }).waitFor({ timeout: 5000 })

  await page.getByRole('button', { name: '预览', exact: true }).click()
  const wikiLink = page.locator('[data-note-title="知识图谱"]')
  await wikiLink.waitFor({ state: 'visible' })

  await page
    .getByRole('navigation', { name: '知识库视图' })
    .getByRole('button', { name: '知识图谱', exact: true })
    .click()
  await page.locator('.graph-canvas canvas[data-id="layer2-node"]').waitFor({ state: 'visible', timeout: 10000 })
  await page.waitForTimeout(900)
  const canvasSize = await page.locator('.graph-canvas').evaluate((element) => ({
    width: element.clientWidth,
    height: element.clientHeight,
  }))
  if (canvasSize.width < 300 || canvasSize.height < 300) {
    throw new Error(`Graph canvas is too small: ${canvasSize.width}x${canvasSize.height}`)
  }
  const nonTransparentPixels = await page
    .locator('.graph-canvas canvas[data-id="layer2-node"]')
    .evaluate((canvas) => {
      const context = canvas.getContext('2d')
      const pixels = context.getImageData(0, 0, canvas.width, canvas.height).data
      let count = 0
      for (let index = 3; index < pixels.length; index += 4) {
        if (pixels[index] > 0) count += 1
      }
      return count
    })
  if (nonTransparentPixels < 100) throw new Error('Graph canvas rendered no visible nodes')

  if (errors.length) throw new Error(`Page errors: ${errors.join('; ')}`)

  console.log('Smoke test passed: seed, CRUD, autosave, wiki links, and graph rendering are healthy.')
  await context.close()
} finally {
  await browser.close()
}
