const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");

const root = path.resolve(__dirname, "..");
const shared = fs.readFileSync(path.join(root, "edge-functions/_shared/firebase-auth.js"), "utf8");
assert.match(shared, /aud !== FIREBASE_PROJECT/);
assert.match(shared, /iss !== FIREBASE_ISSUER/);
assert.match(shared, /RSASSA-PKCS1-v1_5/);
assert.match(shared, /Object\.prototype\.hasOwnProperty\.call\(body, "datos"\)/);
for (const name of ["vp2-me", "vp2-crear-mi-perfil", "vp2-actualizar-mi-perfil"]) {
    const source = fs.readFileSync(path.join(root, `edge-functions/${name}.js`), "utf8");
    assert.match(source, /authenticate\(request\)/);
    assert.match(source, /firebase-auth\.js/);
}
console.log("C1 static contract checks passed");
