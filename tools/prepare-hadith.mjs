import {createHash} from 'node:crypto'
import {readFileSync, writeFileSync} from 'node:fs'
import {gzipSync} from 'node:zlib'
import assert from 'node:assert/strict'

// Regenerate from the pinned Arabic JSON snapshots. No network access.
const input = process.argv[2]
assert(input, 'Pass a local directory holding the two Arabic snapshots')
const originals = {
  bukhari: 'f887d8724f75fb6e1d5d29342a173af5346ad9b933173c85e6e3cb570063ea33',
  muslim: '2cb296f3455ff8a3da9f6a0ca3de75da675788b2fb446ad316df297838e48217'
}
const digest = data => createHash('sha256').update(data).digest('hex')
for (const [book, hash] of Object.entries(originals)) {
  const source = readFileSync(input + '/ara-' + book + '.min.json')
  assert.equal(digest(source), hash)
  const {hadiths} = JSON.parse(source)
  const ids = new Set()
  const lines = hadiths.filter(h => /\p{Script=Arabic}/u.test(h.text)).map(h => {
    const id = String(h.hadithnumber)
    assert(!ids.has(id) && /^\d+(\.\d+)?$/.test(id))
    ids.add(id)
    assert(!/[|\n\r]/.test(h.text))
    return [id, h.reference.book, h.text].join('|')
  })
  for (const part of [0, 1]) {
    const rows = lines.slice(part * 3800, (part + 1) * 3800)
    const text = rows.join('\n') + '\n'
    const file = book + part + '.txt'
    const bytes = gzipSync(text, {level: 9})
    console.log(file, rows.length, digest(text), bytes.length)
    writeFileSync('androidApp/src/main/assets/' + file + '.gz', bytes)
  }
}
