import test from "node:test"
import assert from "node:assert/strict"
import { readFileSync } from "node:fs"
import { createHash } from "node:crypto"
import { gunzipSync } from "node:zlib"

const base = new URL("../androidApp/src/main/", import.meta.url)
const bytes = path => readFileSync(new URL(path, base))
const sha = data => createHash("sha256").update(data).digest("hex")
const source = file => readFileSync(new URL("../shared/src/commonMain/kotlin/com/thakkir/shared/" + file, import.meta.url), "utf8")

test("Tanzil text, notice, surahs, sequential verse identifiers and all page boundaries", () => {
  const metadata = gunzipSync(bytes("assets/quran-data.xml.gz"))
  const quran = gunzipSync(bytes("assets/quran.txt.gz"))
  assert.equal(sha(metadata), "8867c1d88191472adec9db694b3cd9f135b1a2ef580574d32cf888dcb22c5c7a")
  assert.equal(sha(quran), "bf4f57b968d03f4131c070b1e285da9be0e0a108a21c910e872801ca273312c8")
  const xml = metadata.toString("utf8")
  const text = quran.toString("utf8")
  assert.ok(text.includes("Copyright (C) 2007-2026 Tanzil Project"))
  const lines = text.split(/\r?\n/).filter(x => x && !x.startsWith("#"))
  assert.equal(lines.length, 6236)
  const surahs = [...xml.matchAll(/<sura index="(\d+)" ayas="(\d+)" start="(\d+)"/g)]
  const pages = [...xml.matchAll(/<page index="(\d+)" sura="(\d+)" aya="(\d+)"/g)]
  assert.equal(surahs.length, 114)
  assert.equal(pages.length, 604)
  let cursor = 0
  for (const [i, [, n, count, start]] of surahs.entries()) {
    assert.equal(+n, i + 1)
    assert.equal(+start, cursor)
    for (let a = 1; a <= +count; ++a) {
      const [s, v, verse] = lines[cursor++].split("|")
      assert.deepEqual([+s, +v], [+n, a])
      assert.ok(verse.trim().length > 0)
    }
  }
  assert.equal(cursor, lines.length)
  let previous = -1
  for (const [i, [, page, s, a]] of pages.entries()) {
    const line = +surahs[+s-1][3] + +a-1
    assert.equal(+page, i + 1)
    assert.ok(line > previous && lines[line].startsWith(s + "|" + a + "|"))
    previous = line
  }
})

test("CC0 Adhan recording is the reviewed Ogg asset", () => {
  const audio = bytes("res/raw/adhan.ogg")
  assert.equal(audio.subarray(0, 4).toString(), "OggS")
  assert.equal(sha(audio), "3b350bc210d657727578ed977e32323c06b63c2088c3ebcea9fc9afb7d487702")
})

test("legacy collection IDs stay contiguous, with four reader passages per daily group", () => {
  for (const collection of ["beads", "morning", "evening"]) {
    const offset = collection === "beads" ? 1 : 5
    const ids = [...source(collection + ".kt").matchAll(/Dhikr\((\d+),/g)].map(m => +m[1])
    assert.deepEqual(ids, Array.from({ length: 18 }, (_, i) => i + offset))
  }
})
