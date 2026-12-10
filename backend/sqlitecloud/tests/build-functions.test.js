const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const root = path.resolve(__dirname, "..");
const auth = fs.readFileSync(path.join(root, "edge-functions/_shared/vp2-auth.js"), "utf8");
for (const marker of ["RS256", "VP2_PROJECT", "VP2_ISSUER", "claims.exp <= now", "firebaseToken", "body.keys", "REVISOR", "ADMINISTRADOR"]) assert.ok(auth.includes(marker), `missing ${marker}`);
assert.equal((auth.match(/"vp2-[^"]+": \{/g) || []).length, 23);
console.log("C1 auth and route inventory checks passed");
