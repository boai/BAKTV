import test from 'node:test'
import assert from 'node:assert/strict'
import {
  licenseAllowed,
  licenseName,
  parseArtistTitle,
  parseDuration,
  isBlockedTitle,
  mergeCatalogs,
  buildSong,
  hashFileName,
  selectNewIdentifiers,
} from './catalog-lib.mjs'

test('许可白名单允许 PD/CC0/BY，拒绝 NC/ND/未知', () => {
  assert.equal(licenseAllowed('http://creativecommons.org/licenses/by/3.0/'), true)
  assert.equal(licenseAllowed('https://creativecommons.org/publicdomain/zero/1.0/'), true)
  assert.equal(licenseAllowed('http://creativecommons.org/licenses/publicdomain/'), true)
  assert.equal(licenseAllowed('https://creativecommons.org/licenses/by-sa/4.0/'), true)
  assert.equal(licenseAllowed('https://creativecommons.org/licenses/by-nc-nd/3.0/'), false)
  assert.equal(licenseAllowed('https://example.com/license'), false)
  assert.equal(licenseAllowed(''), false)
  assert.equal(licenseName('https://creativecommons.org/publicdomain/zero/1.0/'), 'CC0 1.0')
})

test('文件名解析', () => {
  assert.deepEqual(parseArtistTitle('PKL001A-01 - Bill Haley - Rock Around The Clock.mp4'), {
    artist: 'Bill Haley',
    title: 'Rock Around The Clock',
  })
  assert.deepEqual(parseArtistTitle('Karaoke navideño.mp4'), {
    artist: '',
    title: 'Karaoke navideño',
  })
})

test('时长解析', () => {
  assert.equal(parseDuration('615.32'), 615)
  assert.equal(parseDuration('10:15'), 615)
  assert.equal(parseDuration('1:02:03'), 3723)
  assert.equal(parseDuration(null), null)
})

test('屏蔽商业合辑/成人内容', () => {
  assert.equal(isBlockedTitle('Classic Karaoke Laserdisc Collection 1'), true)
  assert.equal(isBlockedTitle('Karaoke Navideño'), false)
  assert.equal(isBlockedTitle('Nude Karaoke'), true)
})

test('自动发现只选择新条目并限制数量', () => {
  assert.deepEqual(selectNewIdentifiers(['a', 'b'], ['a', 'c', 'd', 'e'], 2), ['c', 'd'])
  assert.deepEqual(selectNewIdentifiers([], ['a', 'a'], 5), ['a'])
})

test('合并去重、保留旧 addedAt 并提升版本', () => {  const old = {
    schemaVersion: 1,
    version: 3,
    updatedAt: '2026-01-01T00:00:00Z',
    songs: [{ id: 'a', title: 'A', artist: 'X', addedAt: '2025-01-01' }],
  }
  const incoming = [
    { id: 'a', title: 'A', artist: 'X', addedAt: '2026-11-28' },
    { id: 'b', title: 'B', artist: 'Y', addedAt: '2026-11-28' },
  ]
  const merged = mergeCatalogs(old, incoming, 10)
  assert.equal(merged.version, 4)
  assert.deepEqual(merged.songs.map((song) => song.id), ['a', 'b'])
  assert.equal(merged.songs[0].addedAt, '2025-01-01')

  const unchanged = mergeCatalogs(merged, [], 10)
  assert.equal(unchanged.version, 4)
})

test('buildSong 带许可与直链', () => {
  const song = buildSong({
    identifier: 'demo',
    file: { name: 'Karaoke navideño.mp4', length: '615.32' },
    metadata: {
      title: 'Karaoke Navideño',
      creator: 'Residencia Santa María',
      licenseurl: 'https://creativecommons.org/publicdomain/zero/1.0/',
    },
    existingById: new Map(),
    blockedWords: [],
  })
  assert.equal(song.kind, 'VIDEO')
  assert.equal(song.durationSec, 615)
  assert.equal(song.license.name, 'CC0 1.0')
  assert.match(song.mediaUrl, /^https:\/\/archive\.org\/download\/demo\//)
  const again = buildSong({
    identifier: 'demo',
    file: { name: 'Karaoke navideño.mp4', length: 615 },
    metadata: { title: 'Karaoke Navideño', licenseurl: 'https://creativecommons.org/publicdomain/zero/1.0/' },
    existingById: new Map([[song.id, song]]),
    blockedWords: [],
  })
  assert.equal(again.id, song.id)
  assert.equal(again.addedAt, song.addedAt)
  assert.equal(hashFileName('x'), hashFileName('x'))
})
