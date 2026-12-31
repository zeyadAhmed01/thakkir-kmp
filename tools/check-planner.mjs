import {test} from 'node:test'
import assert from 'node:assert/strict'
import {readFileSync} from 'node:fs'
import {gunzipSync} from 'node:zlib'
import {createHash} from 'node:crypto'

const assets = new URL('../androidApp/src/main/assets/', import.meta.url)
const snapshots = [
  ['bukhari0.txt', 3800, 'bef82fd01b3f0eb9545de45730a29dabe7daa98c9f5c7619a794ae4ff6aceff0'],
  ['bukhari1.txt', 3780, '26a3cb0bb8718db36715765d28a8c201d6c0a77739fffe091c00d890643837f8'],
  ['muslim0.txt', 3800, '399ac842f07b4ef035e3a958ebda2f3d690edb4bde59b22cc6063278f2a93e18'],
  ['muslim1.txt', 3560, '84e700d63dda503fc6058cfe31af121bbae1d6bc2cef48d033ce58e07b442d39'],
]
for (const [book, total, section, prayers] of [['bukhari', 7580, 80, 106], ['muslim', 7360, 48, 124]]) {
  test(book + ' offline texts, IDs and invocations', () => {
    const ids = new Set()
    let count = 0
    for (const [file, size, expected] of snapshots.filter(([file]) => file.startsWith(book))) {
      const bytes = gunzipSync(readFileSync(new URL(file + '.gz', assets)))
      assert.equal(createHash('sha256').update(bytes).digest('hex'), expected)
      const rows = new TextDecoder('utf-8', {fatal: true}).decode(bytes).trimEnd().split('\n')
      assert.equal(rows.length, size)
      for (const line of rows) {
        const [id, chapter, text] = line.split('|')
        assert(!ids.has(id))
        assert.match(id, /^\d{1,5}(\.\d{1,3})?$/)
        assert.match(chapter, /^\d+$/)
        assert.match(text, /\p{Script=Arabic}/u)
        ids.add(id)
        if (Number(chapter) === section) count++
      }
    }
    assert.equal(ids.size, total)
    assert.equal(count, prayers)
  })
}
test('Quran supplication references are unique and exist in the verified text', () => {
  const source = readFileSync(new URL('../shared/src/commonMain/kotlin/com/thakkir/shared/TextCollection.kt', import.meta.url), 'utf8')
  const rows = gunzipSync(readFileSync(new URL('quran.txt.gz', assets))).toString('utf8').split('\n')
  const verses = new Set(rows.map(line => line.split('|').slice(0, 2).join(':')))
  const refs = [...source.matchAll(/"(\d+:\d+)"/g)].map(match => match[1])
  assert.equal(refs.length, 40)
  assert.equal(new Set(refs).size, refs.length)
  for (const ref of refs) assert(verses.has(ref))
})
