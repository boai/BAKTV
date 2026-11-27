#!/usr/bin/env node
/** 校验 catalog.json 的结构、许可、id 唯一与 URL。 */
import fs from 'node:fs/promises'
import path from 'node:path'
import { fileURLToPath } from 'node:url'
import { licenseAllowed } from './catalog-lib.mjs'

const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..')
const catalogPath = path.join(root, 'catalog', 'catalog.json')
const catalog = JSON.parse(await fs.readFile(catalogPath, 'utf8'))
const errors = []

if (catalog.schemaVersion !== 1) errors.push('schemaVersion 必须为 1')
if (!Number.isInteger(catalog.version) || catalog.version < 0) errors.push('version 非法')
if (!Array.isArray(catalog.songs)) errors.push('songs 必须是数组')

const ids = new Set()
for (const song of catalog.songs || []) {
  const label = song?.id || '(无 id)'
  if (!song?.id || ids.has(song.id)) errors.push(`id 缺失或重复：${label}`)
  ids.add(song?.id)
  if (!song?.title) errors.push(`缺少 title：${label}`)
  if (song?.source !== 'ONLINE') errors.push(`source 必须为 ONLINE：${label}`)
  if (!['VIDEO', 'AUDIO'].includes(song?.kind)) errors.push(`kind 非法：${label}`)
  if (!/^https?:\/\//.test(String(song?.mediaUrl || ''))) errors.push(`mediaUrl 非法：${label}`)
  if (!licenseAllowed(song?.license?.url)) errors.push(`许可不合格：${label} (${song?.license?.url})`)
  if (!song?.license?.name) errors.push(`缺少许可名称：${label}`)
  if (!song?.sourceUrl) errors.push(`缺少来源链接：${label}`)
}

if (errors.length) {
  console.error(`目录校验失败（${errors.length} 项）：`)
  for (const error of errors) console.error(`- ${error}`)
  process.exit(1)
}
console.log(`目录校验通过：v${catalog.version}，${catalog.songs.length} 首`)
