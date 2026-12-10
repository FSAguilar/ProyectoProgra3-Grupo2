const profile = await vp2Profile(auth.uid);
return profile ? vp2Result(200, "OK", "Perfil encontrado", profile) : vp2ProfileMissing();
