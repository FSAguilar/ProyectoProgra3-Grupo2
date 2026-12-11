const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const test = require("node:test");
const { bundles } = require("../scripts/build-functions.js");
const AsyncFunction = Object.getPrototypeOf(async function () {}).constructor;

test("every listed bundle is current, standalone and has one verifier", () => {
    const directory = path.join(__dirname, "../dist");
    const generated = bundles();
    assert.equal(Object.keys(generated).length, 23);
    const openapi = fs.readFileSync(path.join(__dirname, "../../../docs/api/openapi.yaml"), "utf8");
    const documented = Array.from(openapi.matchAll(/^  \/functions\/(vp2-[\w-]+):\r?\n    post:\r?\n      security: \[\]/gm),
        ([, name]) => name + ".js");
    assert.deepEqual(documented.sort(), Object.keys(generated).sort());
    assert.deepEqual(fs.readdirSync(directory).filter(n => n.endsWith(".js")).sort(), Object.keys(generated).sort());
    for (const [file, source] of Object.entries(generated)) {
        assert.equal(fs.readFileSync(path.join(directory, file), "utf8").replace(/\r\n/g, "\n"), source, file);
        assert.equal((source.match(/async function verifyFirebaseToken\(/g) || []).length, 1, file);
        assert.doesNotMatch(source, /revisor-local-prueba|admin-local-prueba|\brequire\(|request\.params/);
        assert.doesNotThrow(() => new AsyncFunction("request", "connection", "fetch", "crypto", source), file);
    }
});
