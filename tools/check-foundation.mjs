// Optional desktop checks after the Android build. Uses only Node built-ins.
import assert from "node:assert/strict"
import { readFileSync, readdirSync } from "node:fs"
import { join, resolve } from "node:path"
import { fileURLToPath } from "node:url"
import { DatabaseSync } from "node:sqlite"
import { runInNewContext } from "node:vm"
import test from "node:test"

const root = fileURLToPath(new URL("../", import.meta.url))
const read = file => readFileSync(resolve(root, file), "utf8")
const schema = version => JSON.parse(read(
  "shared/schemas/com.thakkir.shared.data.SebhaDatabase/" + version + ".json"
)).database.entities[0]

function generated(from) {
  const dir = join(root, "shared/build/generated/ksp/android/androidMain")
  const files = readdirSync(dir, { recursive: true }).filter(name =>
    name.endsWith("SebhaDatabase_AutoMigration_" + from + "_" + (from + 1) + "_Impl.kt")
  )
  assert.equal(files.length, 1, "Build the Android app to generate Room migrations first")
  const sql = [...read(join(dir, files[0])).matchAll(/connection\.execSQL\("([^"]+)"\)/g)]
  assert.ok(sql.length > 0)
  return sql.map(match => match[1])
}

for (const start of [1, 2]) {
  test("Room SQL upgrades version " + start + " to 3 without losing the count", () => {
    const db = new DatabaseSync(":memory:")
    try {
      const old = schema(start)
      db.exec(old.createSql.replace("${TABLE_NAME}", old.tableName))
      db.exec("INSERT INTO " + old.tableName + " (id, count) VALUES (1, 2147483649)")
      for (let version = start; version < 3; version++) {
        for (const sql of generated(version)) db.exec(sql)
      }
      const fields = db.prepare("PRAGMA table_info(sebha_counter)").all()
      const latest = schema(3)
      assert.deepEqual(fields.map(col => [col.name, col.type, Boolean(col.notnull)]),
        latest.fields.map(col => [col.columnName, col.affinity, Boolean(col.notNull)]))
      assert.deepEqual(fields.filter(col => col.pk).map(col => col.name), ["id"])
      const row = db.prepare("SELECT * FROM sebha_counter").get()
      assert.deepEqual({ ...row }, { id: 1, count: 2147483649, preferences: null, legacy: null, rollback: null })
      assert.equal(db.prepare("PRAGMA integrity_check").get().integrity_check, "ok")
    } finally {
      db.close()
    }
  })
}

for (const file of ["web-raw", "web-v2", "web-zustand"]) {
  test("Legacy export preserves " + file + " and includes only known sidecars", async () => {
    const raw = read("examples/" + file + ".json")
    const storage = new Map([
      [file === "web-raw" ? "thakkir_state" : "thakkir_state_v2", raw],
      ["custom_adhkar", "[]"], ["unrelated", "excluded"],
    ])
    let download
    let clicks = 0
    runInNewContext(read("tools/export-legacy.js"), {
      localStorage: { getItem: key => storage.get(key) ?? null },
      document: { createElement: () => ({ click: () => clicks++ }) },
      Blob, setTimeout: () => {}, URL: { createObjectURL: blob => { download = blob; return "local" } },
    }, { timeout: 1000 })
    const output = JSON.parse(await download.text())
    assert.equal(clicks, 1)
    assert.equal(output.version, 2)
    assert.deepEqual(output.data.thakkirExtras, { custom_adhkar: "[]" })
    delete output.data.thakkirExtras
    assert.deepEqual(output.data, JSON.parse(read("examples/web-raw.json")))
  })
}
