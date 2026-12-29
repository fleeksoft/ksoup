// Toolchain 0.15 links Kotlin/JS tests without a runner. Both web suites use
// the same on-disk fixtures as native tests, so also run Wasm/JS under Node.
import assert from 'node:assert/strict'
import { createRequire } from 'node:module'
import { describe, it } from 'node:test'
import { pathToFileURL } from 'node:url'

const [platform, name, buildDir = 'build'] = process.argv.splice(2)
const variant = { js: 'release', wasmJs: 'debug' }[platform]
assert.ok(variant && name, 'Expected a web platform and a test module')
const output = pathToFileURL(`${buildDir}/artifacts/CompiledWebArtifact/${name}${platform}Test${variant}/kotlin-output/`)

// Adapt kotlin.test's Jasmine interface to Node. Report empty suites as errors.
let registered = 0
Object.assign(globalThis, {
  require: createRequire(import.meta.url),
  describe,
  xdescribe: describe.skip,
  it(...args) {
    registered++
    return it(...args)
  },
  xit: it.skip,
})

if (platform === 'wasmJs') globalThis.kotlinTest = {}
const suite = await import(new URL(`${name}_test.mjs`, output))
if (platform === 'wasmJs') suite.startUnitTests()
assert.ok(registered > 0, `No ${platform} tests registered for ${name}`)
