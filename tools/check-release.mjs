import { test } from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { gunzipSync } from 'node:zlib'

const read = file => readFileSync(new URL('../' + file, import.meta.url))
const source = file => read(file).toString('utf8').replaceAll('\r', '')
const main = 'androidApp/src/main/'
const licenses = main + 'assets/licenses/'
const shared = 'shared/src/commonMain/kotlin/com/thakkir/shared/'

test('offline notices preserve the license, Tanzil terms and module attribution', () => {
  assert.equal(source(licenses + 'thakkir.txt'), source('LICENSE'))
  const tanzil = gunzipSync(read(main + 'assets/quran.txt.gz')).toString('utf8')
  const normalize = s => s.trim().split(/\r?\n/).map(line => line.trimEnd()).join('\n')
  const footer = tanzil.indexOf('# PLEASE DO NOT')
  assert.ok(footer > 0)
  assert.equal(normalize(source(licenses + 'tanzil.txt')), normalize(tanzil.slice(footer)))
  const modules = source(licenses + 'modules.txt').trim().split('\n')
  assert.equal(new Set(modules.map(line => line.split(' ')[0])).size, modules.length)
  for (const line of modules) {
    assert.match(line, /^\S+:\S+:\S+ (Apache-2\.0|MIT)$/)
    assert.equal(line.endsWith(' MIT'), line.includes('batoulapps'))
  }
  for (const term of ['Aishatu98', 'CC0 1.0', 'tanzil.net', 'hadith-api', 'SQLite', 'Batoul Apps']) {
    assert.ok(source(licenses + 'sources.txt').includes(term))
  }
})

test('local Android identity and private app data stay isolated', () => {
  const manifest = source(main + 'AndroidManifest.xml')
  assert.match(manifest, /android:allowBackup="false"/)
  assert.match(manifest, /android:dataExtractionRules="@xml\/data_extraction_rules"/)
  assert.deepEqual([...manifest.matchAll(/<uses-permission android:name="android.permission.(\w+)"/g)]
    .map(match => match[1]).sort(), ['POST_NOTIFICATIONS', 'RECEIVE_BOOT_COMPLETED', 'SCHEDULE_EXACT_ALARM'])
  const gradle = source('androidApp/build.gradle.kts')
  assert.match(gradle, /applicationId = "com\.thakkir\.poc"/)
  assert.match(gradle, /applicationIdSuffix = "\.rc"/)
  assert.doesNotMatch(gradle, /com\.thakkir\.app/)
  const rules = source(main + 'res/xml/data_extraction_rules.xml')
  for (const section of ['cloud-backup', 'device-transfer']) {
    const block = rules.split('<' + section + '>')[1].split('</' + section + '>')[0]
    for (const domain of ['root','file','sharedpref','database','external','device_root','device_file','device_sharedpref','device_database']) {
      assert.ok(block.includes('exclude domain="' + domain + '" path="."'))
    }
  }
})

function luminance(rgb) {
  const [r, g, b] = rgb.match(/../g).map(hex => {
    const v = parseInt(hex, 16) / 255
    return v <= 0.04045 ? v / 12.92 : ((v + 0.055) / 1.055) ** 2.4
  })
  return r * 0.2126 + g * 0.7152 + b * 0.0722
}

test('body, secondary and accent text contrast on both reading palettes', () => {
  const design = source(shared + 'Design.kt')
  const paper = design.match(/val Paper = (Color\(0xFF\w{6}\))/)[1]
  for (const name of ['light', 'dark']) {
    const palette = design.split('val ' + name + ' = Palette(')[1].split('))')[0]
      .replace('Paper', paper).replace('Color.White', 'Color(0xFFFFFFFF)')
    const colors = [...palette.matchAll(/Color\(0xFF(\w{6})/g)].map(m => m[1])
    assert.equal(colors.length, 7)
    for (const bg of colors.slice(0, 3)) for (const fg of colors.slice(3, 6)) {
      const [a, b] = [luminance(bg), luminance(fg)].sort((x, y) => x - y)
      const ratio = (b + .05) / (a + .05)
      assert.ok(ratio >= 4.5, name + ' ' + fg + ' on ' + bg + ' ' + ratio)
    }
  }
})

test('sampled remembrance wording occurs in the offline Arabic editions', () => {
  // Compare search forms only. A match says nothing about the recommended time or number.
  const normalize = s => s.normalize('NFKD').replace(/[^ء-ي]/g, '').replaceAll('ى', 'ي')
  const book = (name, part) => new Map(
    gunzipSync(read(main + 'assets/' + name + part + '.txt.gz')).toString('utf8').trimEnd()
      .split('\n').map(line => { const [id, , text] = line.split('|'); return [Number(id), text] })
  )
  const bukhari = book('bukhari', 1)
  const muslim = book('muslim', 1)
  const earlier = book('muslim', 0)
  for (const [file, id, record] of [
    ['beads', 8, bukhari.get(7563)], ['beads', 12, muslim.get(6913)],
    ['beads', 16, bukhari.get(6326)], ['Dhikr', 6, earlier.get(1352)],
    ['morning', 22, muslim.get(6913)], ['evening', 22, muslim.get(6913)]
  ]) {
    const item = source(shared + file + '.kt').split('Dhikr(' + id + ', "')[1].split('"')[0]
    assert.ok(normalize(item).length >= 24)
    assert.ok(normalize(record).includes(normalize(item)), file + ' ' + id)
  }
  assert.ok(normalize(earlier.get(1334)).includes(normalize('استغفر ثلاثا')))
  assert.equal(normalize(earlier.get(1352)).split(normalize('ثلاثا وثلاثين')).length - 1, 3)
  const goals = [...source(shared + 'Dhikr.kt').split('private val afterPrayer = listOf(')[1]
    .split('\n)')[0].matchAll(/Dhikr\(\d+, "[^"]+", (\d+),/g)].map(match => +match[1])
  assert.deepEqual(goals, [3, 1, 33, 33, 33, 1])
})
