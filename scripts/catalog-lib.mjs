import { createHash } from 'node:crypto'

/** 许可白名单：PD / CC0 / CC BY / CC BY-SA；明确拒绝 NC/ND。 */
export function licenseAllowed(url) {
  if (!url) return false
  const u = String(url).toLowerCase()
  if (
    u.includes('/nc') || u.includes('/nd') ||
    u.includes('-nc') || u.includes('-nd') ||
    u.includes('by-nc') || u.includes('by-nd')
  ) {
    return false
  }
  return (
    u.includes('publicdomain') ||
    u.includes('/zero/') ||
    u.includes('/licenses/by/') ||
    u.includes('/licenses/by-sa/')
  )
}

export function licenseName(url) {
  const u = String(url || '').toLowerCase()
  if (u.includes('/zero/')) return 'CC0 1.0'
  if (u.includes('mark')) return '公有领域标记 1.0'
  if (u.includes('by-sa')) return 'CC BY-SA'
  if (u.includes('/licenses/by/')) return 'CC BY'
  if (u.includes('publicdomain')) return '公有领域'
  return '开放许可'
}

export const DEFAULT_BLOCK_WORDS = [
  'dvd', 'vcd', 'laserdisc', 'karaoke channel', 'best of', 'collection',
  'volume', 'vol.', 'box set', 'mtv', 'disco', 'midi vision', 'arirang',
  'nude', 'xxx', 'adult', 'sex', 'erotic', 'porn', 'jizz',
]

export function isBlockedTitle(title, words = DEFAULT_BLOCK_WORDS) {
  const t = String(title || '').toLowerCase()
  return words.some((word) => t.includes(String(word).toLowerCase()))
}

/** 从文件名猜标题/歌手；文件名没有歌手时返回空 artist，由调用方回退到条目 creator。 */
export function parseArtistTitle(fileName) {
  const original = String(fileName).replace(/\.[^.]+$/, '')
  const hadCode = /^[A-Za-z]{1,8}\d{1,4}[A-Za-z]?-\d{1,4}\s*-\s*/.test(original)
  const base = original
    .replace(/^[A-Za-z]{1,8}\d{1,4}[A-Za-z]?-\d{1,4}\s*-\s*/, '')
    .replace(/^\s*\d{1,3}[\s._-]+/, '')
    .trim()
  const parts = base.split(/\s+[-–—]\s+/).map((part) => part.trim()).filter(Boolean)
  if (parts.length >= 3) {
    return { artist: parts[0], title: parts.slice(1).join(' - ') }
  }
  if (parts.length === 2) {
    const [first, second] = parts
    if (hadCode) return { artist: first, title: second }
    return first.length > second.length
      ? { artist: first, title: second }
      : { artist: second, title: first }
  }
  return { artist: '', title: base }
}

export function parseDuration(value) {
  if (value === null || value === undefined || value === '') return null
  if (typeof value === 'number') return Math.max(0, Math.round(value))
  const text = String(value).trim()
  if (/^\d+(\.\d+)?$/.test(text)) return Math.max(0, Math.round(Number(text)))
  const parts = text.split(':').map((part) => Number(part))
  if (parts.some((part) => Number.isNaN(part))) return null
  let seconds = 0
  for (const part of parts) seconds = seconds * 60 + part
  return Math.max(0, Math.round(seconds))
}

export function hashFileName(name) {
  return createHash('sha1').update(String(name)).digest('hex').slice(0, 12)
}

/** 从查询结果里挑出尚未收录的条目，限制每次新增数量。 */
export function selectNewIdentifiers(knownIdentifiers, foundIdentifiers, maxNew = 10) {
  const known = new Set(knownIdentifiers || [])
  const result = []
  for (const id of foundIdentifiers || []) {
    if (!id || known.has(id) || result.includes(id)) continue
    result.push(id)
    if (result.length >= maxNew) break
  }
  return result
}

const VIDEO_EXT = /\.(mp4|m4v|webm|ogv)$/i
const AUDIO_EXT = /\.(mp3|ogg|m4a)$/i

export function isMediaFile(file) {
  const name = String(file?.name || '')
  return VIDEO_EXT.test(name) || AUDIO_EXT.test(name)
}

export function mediaRank(file) {
  const name = String(file?.name || '').toLowerCase()
  if (name.endsWith('.mp4') || name.endsWith('.m4v')) return 0
  if (name.endsWith('.webm')) return 1
  if (name.endsWith('.ogv')) return 2
  if (name.endsWith('.mp3')) return 3
  if (name.endsWith('.m4a')) return 4
  if (name.endsWith('.ogg')) return 5
  return 9
}

export function buildSong({ identifier, file, metadata, existingById, blockedWords }) {
  const name = String(file?.name || '')
  if (!isMediaFile(file)) return null
  if (isBlockedTitle(name, blockedWords)) return null
  if (isBlockedTitle(metadata?.title, blockedWords)) return null

  const parsed = parseArtistTitle(name)
  const creatorValue = Array.isArray(metadata?.creator) ? metadata.creator[0] : metadata?.creator
  const creator = creatorValue ? String(creatorValue) : ''
  const itemTitle = String(metadata?.title || '').trim()
  const isVideo = VIDEO_EXT.test(name)
  const fileTitle = parsed.title.replace(/\.ia$/i, '')
  const title = (itemTitle.length > fileTitle.length ? itemTitle : fileTitle) || itemTitle || identifier
  const artist = parsed.artist || creator || '社区卡拉OK'
  const id = `ia:${identifier}:${hashFileName(name)}`
  const existing = existingById?.get(id)
  const addedAt = existing?.addedAt || new Date().toISOString().slice(0, 10)
  const licenseUrl = String(metadata?.licenseurl || '')

  return {
    id,
    title,
    artist,
    language: Array.isArray(metadata?.language) ? metadata.language[0] : (metadata?.language || '其他'),
    tags: ['在线', '卡拉OK', isVideo ? '视频' : '音频'],
    durationSec: parseDuration(file.length),
    kind: isVideo ? 'VIDEO' : 'AUDIO',
    mediaUrl: `https://archive.org/download/${encodeURIComponent(identifier)}/${encodeURIComponent(name)}`,
    coverUrl: `https://archive.org/services/img/${encodeURIComponent(identifier)}`,
    license: {
      name: licenseName(licenseUrl),
      url: licenseUrl,
      attribution: `${creator || identifier} · ${licenseName(licenseUrl)}`,
    },
    source: 'ONLINE',
    sourceUrl: `https://archive.org/details/${encodeURIComponent(identifier)}`,
    addedAt,
  }
}

function normalizeSong(song) {
  return {
    id: song.id,
    title: song.title,
    artist: song.artist,
    language: song.language,
    tags: song.tags,
    durationSec: song.durationSec,
    kind: song.kind,
    mediaUrl: song.mediaUrl,
    coverUrl: song.coverUrl,
    license: song.license,
    source: song.source,
    sourceUrl: song.sourceUrl,
  }
}

/** 合并旧目录与新条目：保留旧 addedAt，内容变化时 version+1。 */
export function mergeCatalogs(existing, incoming, maxSongs = 120) {
  const byId = new Map()
  for (const song of existing?.songs || []) byId.set(song.id, song)
  for (const song of incoming || []) {
    if (!song) continue
    const previous = byId.get(song.id)
    byId.set(song.id, { ...song, addedAt: previous?.addedAt || song.addedAt })
  }
  const songs = [...byId.values()].slice(0, maxSongs)
  const before = JSON.stringify((existing?.songs || []).map(normalizeSong))
  const after = JSON.stringify(songs.map(normalizeSong))
  const changed = before !== after
  return {
    schemaVersion: 1,
    version: changed ? (existing?.version || 0) + 1 : (existing?.version || 0),
    updatedAt: changed ? new Date().toISOString() : (existing?.updatedAt || null),
    songs,
  }
}

export function writeAttributions(songs) {
  const lines = [
    '# 在线曲库许可与来源',
    '',
    '本文件由 `scripts/update-catalog.mjs` 自动生成。应用只保存媒体直链，不转载媒体文件。',
    '',
    '| 歌曲 | 歌手 | 许可 | 来源 |',
    '| --- | --- | --- | --- |',
  ]
  for (const song of songs || []) {
    const license = song?.license?.name || '未知'
    lines.push(`| ${escapeCell(song.title)} | ${escapeCell(song.artist)} | ${escapeCell(license)} | ${song.sourceUrl || ''} |`)
  }
  lines.push('')
  return lines.join('\n')
}

function escapeCell(value) {
  return String(value ?? '').replace(/\|/g, '\\|').replace(/\n/g, ' ')
}
