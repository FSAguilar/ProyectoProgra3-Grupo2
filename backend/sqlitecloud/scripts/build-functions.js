const fs = require("node:fs");
const path = require("node:path");
const root = path.resolve(__dirname, "..");
const shared = fs.readFileSync(path.join(root, "edge-functions/_shared/vp2-auth.js"), "utf8");
const legacyRoot = path.join(root, "legacy/edge-functions");
const output = path.join(root, "dist");
fs.mkdirSync(output, { recursive: true });
for (const [functionName, definition] of Object.entries(extractDefinitions(shared))) {
    if (definition.profile) {
        const profileHandler = definition.profile === "me"
            ? `const row = await vp2Current(auth.claims); return row ? vp2Result(200,"OK","Perfil encontrado",row,true) : vp2Result(404,"USER_NOT_FOUND","Perfil inexistente");`
            : `if (typeof auth.datos.nombre !== "string" || auth.datos.nombre.trim().length < 2 || auth.datos.nombre.trim().length > 80) return vp2Result(400,"INVALID_DATA","nombre debe tener entre 2 y 80 caracteres"); const existing = await vp2Current(auth.claims); ${definition.profile === "create" ? `if (!existing) await connection.sql("INSERT INTO usuarios(id,nombre,email,reputacionKarma,estado,rol) VALUES(?,?,?,0,'ACTIVA','USUARIO') ON CONFLICT(id) DO NOTHING",auth.claims.sub,auth.datos.nombre.trim(),auth.claims.email.trim().toLowerCase());` : `if (!existing) return vp2Result(404,"USER_NOT_FOUND","Perfil inexistente"); await connection.sql("UPDATE usuarios SET nombre=? WHERE id=?",auth.datos.nombre.trim(),auth.claims.sub);`} const row = await vp2Current(auth.claims); return row ? vp2Result(200,"${definition.profile === "create" ? "OK" : "UPDATED"}","Perfil disponible",row,true) : vp2Result(503,"PROFILE_UNAVAILABLE","Perfil no disponible");`;
        fs.writeFileSync(path.join(output, `${functionName}.js`), `${shared}\nconst auth = await vp2Authenticate(request); if (auth.error) return auth.error; if (!auth.claims.email_verified) return vp2Result(401,"UNAUTHENTICATED","Correo no verificado"); ${profileHandler}\n`);
        continue;
    }
    const legacy = fs.readFileSync(path.join(legacyRoot, `${definition.legacy}.js`), "utf8").replace(/\brequest\b/g, "vp2Request");
    const activeCheck = `const permission = await vp2RequireActive(auth.claims, ${JSON.stringify(definition.roles || ["USUARIO", "REVISOR", "ADMINISTRADOR"])}); if (permission.error) return permission.error;`;
    const params = `{ ...(request.params || {}), ...(auth.datos || {}) }`;
    const actor = definition.actor ? `params.${definition.actor} = auth.claims.sub;` : "";
    const dataActor = definition.dataActor ? `datos.${definition.dataActor} = auth.claims.sub;` : "";
    const bundle = `${shared}\nconst auth = await vp2Authenticate(request);\nif (auth.error) return auth.error;\n${activeCheck}\nconst params = ${params};\nconst datos = { ...auth.datos };\n${actor}\n${dataActor}\nconst vp2Request = { params, data: datos };\n${legacy}\n`;
    fs.writeFileSync(path.join(output, `${functionName}.js`), bundle);
}
function extractDefinitions(source) {
    const block = source.match(/const VP2_DEFINITIONS = (\{[\s\S]*?\n\});/);
    if (!block) throw new Error("VP2_DEFINITIONS missing");
    return Function(`return (${block[1]})`)();
}
console.log(`Generated ${Object.keys(extractDefinitions(shared)).length} authenticated Edge Functions in ${output}`);
