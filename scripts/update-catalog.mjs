#!/usr/bin/env node
/**
 * 更新在线曲库目录：
 * - 只处理 sources.json 中人工核验的开放许可条目；
 * - 校验许可白名单、标题屏蔽词、媒体格式；
 * - 保留旧条目的 addedAt，内容变化时提升 version；
 * - 生成 catalog/catalog.json 与 catalog/ATTRIBUTIONS.md。
 */
import fs from 'node:fs/promises'
import path from 'node:path'
import { fileURLToPath } from 'node:url'
import {
  buildSong,
  isBlockedTitle,
  licenseAllowed,
  mediaRank,
  mergeCatalogs,
  selectNewIdentifiers,
  writeAttributions,
} from './catalog-lib.mjs'

const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..')
const catalogPath = path.join(root, 'catalog', 'catalog.json')
const sourcesPath = path.join(root, 'catalog', 'sources.json')
const attributionsPath = path.join(root, 'catalog', 'ATTRIBUTIONS.md')

async function readJson(file) {
  try {
    return JSON.parse(await fs.readFile(file, 'utf8'))
  } catch {
    return null
  }
}

async function getJson(url) {
  const response = await fetch(url, {
    headers: { 'User-Agent': 'BAKTV-catalog-updater/1.0 (+https://github.com/boai/BAKTV)' },
  })
  if (!response.ok) throw new Error(`HTTP ${response.status} @ ${url}`)
  return response.json()
}

const sources = await readJson(sourcesPath)
if (!sources) {
  console.error('缺少 catalog/sources.json')
  process.exit(1)
}
const existing = (await readJson(catalogPath)) || {
  schemaVersion: 1,
  version: 0,
  updatedAt: null,
  songs: [],
}
const existingById = new Map((existing.songs || []).map((song) => [song.id, song]))

// 自动发现：只从 sources.queries 指定的范围找新条目，仍经过许可/屏蔽词/媒体过滤
const discoveredIds = []
if (sources.allowAutoDiscovery !== false) {
  for (const query of sources.queries || []) {
    try {
      const url = 'https://archive.org/advancedsearch.php?q=' + encodeURIComponent(query) +
        '&fl[]=identifier&rows=50&output=json&sort[]=addeddate%20desc'
      const data = await getJson(url)
      for (const doc of data.response?.docs || []) {
        if (doc.identifier) discoveredIds.push(doc.identifier)
      }
    } catch (error) {
      console.warn(`查询失败：${query} — ${error.message}`)
    }
  }
}
const knownIdentifiers = [
  ...(sources.items || []),
  ...((existing.songs || [])
    .map((song) => String(song.id || '').split(':')[1])
    .filter(Boolean)),
]
const newIdentifiers = selectNewIdentifiers(
  knownIdentifiers,
  discoveredIds,
  sources.maxNewPerRun ?? 10,
)
const identifiers = [...new Set([...(sources.items || []), ...newIdentifiers])]
if (newIdentifiers.length > 0) {
  console.log(`自动发现新条目：${newIdentifiers.join(', ')}`)
}

const incoming = []
const seen = new Set()
const maxPerItem = sources.maxPerItem ?? 1

for (const identifier of identifiers) {
  try {
    const metadata = await getJson(`https://archive.org/metadata/${encodeURIComponent(identifier)}`)
    const meta = metadata.metadata || {}
    if (!licenseAllowed(meta.licenseurl)) {
      console.warn(`跳过许可不合格：${identifier} (${meta.licenseurl || '无许可'})`)
      continue
    }
    if (isBlockedTitle(meta.title, sources.blockedTitleWords)) {
      console.warn(`跳过屏蔽标题：${identifier}`)
      continue
    }

    const files = (metadata.files || [])
      .filter((file) => file && file.name)
      .sort(mediaRank)
    const groups = new Map()
    for (const file of files) {
      const base = String(file.name).replace(/\.[^.]+$/, '').toLowerCase()
      if (!groups.has(base)) groups.set(base, [])
      groups.get(base).push(file)
    }

    let count = 0
    for (const group of groups.values()) {
      if (count >= maxPerItem) break
      const file = group.sort(mediaRank)[0]
      const song = buildSong({
        identifier,
        file,
        metadata: meta,
        existingById,
        blockedWords: sources.blockedTitleWords,
      })
      if (song && !seen.has(song.id)) {
        incoming.push(song)
        seen.add(song.id)
        count += 1
      }
    }
    if (count === 0) console.warn(`没有可用媒体文件：${identifier}`)
  } catch (error) {
    console.warn(`条目失败：${identifier} — ${error.message}`)
  }
}

const merged = mergeCatalogs(existing, incoming, sources.maxSongs ?? 120)
await fs.mkdir(path.dirname(catalogPath), { recursive: true })
await fs.writeFile(catalogPath, `${JSON.stringify(merged, null, 2)}\n`, 'utf8')
await fs.writeFile(attributionsPath, writeAttributions(merged.songs), 'utf8')
console.log(`catalog v${merged.version}: ${merged.songs.length} 首`)
