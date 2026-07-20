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
  const graphCanvas = page.locator('.graph-canvas canvas[data-graph-renderer="three"]')
  const graphHost = page.locator('.graph-canvas')
  await graphCanvas.waitFor({ state: 'visible', timeout: 15000 })
  await page.locator('.graph-space-status.settled').waitFor({ state: 'visible', timeout: 15000 })
  await page.waitForTimeout(700)
  const canvasSize = await page.locator('.graph-canvas').evaluate((element) => ({
    width: element.clientWidth,
    height: element.clientHeight,
  }))
  if (canvasSize.width < 300 || canvasSize.height < 300) {
    throw new Error(`Graph canvas is too small: ${canvasSize.width}x${canvasSize.height}`)
  }
  const nodeCount = await graphHost.evaluate((element) => element.__noteGraph3d?.nodeCount() || 0)
  if (nodeCount < 7) throw new Error(`Expected at least 7 graph nodes, found ${nodeCount}`)

  const renderStats = await graphCanvas.evaluate(async (canvas) => {
    await new Promise((resolve) => requestAnimationFrame(() => requestAnimationFrame(resolve)))
    const gl = canvas.getContext('webgl2') || canvas.getContext('webgl')
    if (!gl) return null
    gl.finish()
    const pixels = new Uint8Array(canvas.width * canvas.height * 4)
    gl.readPixels(0, 0, canvas.width, canvas.height, gl.RGBA, gl.UNSIGNED_BYTE, pixels)
    let nonBackground = 0
    let vivid = 0
    for (let index = 0; index < pixels.length; index += 64) {
      const red = pixels[index]
      const green = pixels[index + 1]
      const blue = pixels[index + 2]
      if (Math.abs(red - 11) + Math.abs(green - 16) + Math.abs(blue - 13) > 18) {
        nonBackground += 1
      }
      if (Math.max(red, green, blue) - Math.min(red, green, blue) > 24 && Math.max(red, green, blue) > 65) {
        vivid += 1
      }
    }
    return { nonBackground, vivid }
  })
  if (!renderStats || renderStats.nonBackground < 100 || renderStats.vivid < 10) {
    throw new Error(`3D graph rendered insufficient visible pixels: ${JSON.stringify(renderStats)}`)
  }

  const cameraBefore = await graphHost.evaluate((element) => element.__noteGraph3d?.camera())
  await page.waitForTimeout(700)
  const cameraAfter = await graphHost.evaluate((element) => element.__noteGraph3d?.camera())
  const cameraShift = Math.hypot(
    cameraAfter.x - cameraBefore.x,
    cameraAfter.y - cameraBefore.y,
    cameraAfter.z - cameraBefore.z,
  )
  if (cameraShift < 0.05) throw new Error('3D graph camera did not auto-rotate')

  if (errors.length) throw new Error(`Page errors: ${errors.join('; ')}`)

  console.log('Smoke test passed: seed, CRUD, autosave, wiki links, and 3D graph rendering are healthy.')
  await context.close()
} finally {
  await browser.close()
}
