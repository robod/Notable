# Firma y publicación de releases

La clave de firma vive fuera del repositorio, en `release-signing/`. No la subas nunca a Git.

## Secretos de GitHub

Para que `Publicar release firmada` compile y firme el APK, guarda estos secretos en
GitHub: Ajustes del repositorio → Secrets and variables → Actions.

| Secreto | Valor |
| --- | --- |
| `KEYSTORE_BASE64` | Contenido de `notable-release.jks` en base64 |
| `KEYSTORE_PASSWORD` | Contraseña del almacén |
| `KEY_ALIAS` | Alias de la clave |
| `KEY_PASSWORD` | Contraseña de la clave |

Para crear el texto base64 del almacén:

```bash
base64 -w0 release-signing/notable-release.jks
```

## Uso

- Sube una etiqueta `vX.Y.Z` para crear una release con el APK firmado: `git tag v1.0.1 && git push origin v1.0.1`.
- La versión del APK sale de la etiqueta: `versionName` es `X.Y.Z` y `versionCode` es `X * 10000 + Y * 100 + Z`. Por ejemplo, `v1.0.1` da `1.0.1` y `10001`.
- En compilaciones locales sin etiqueta se usan los valores de siempre: `1.6.1` y `45`.
- La rama por defecto del repositorio es `modernize`, para que el flujo esté disponible en Actions.
- También puedes lanzar el flujo a mano desde Actions sobre una rama; en ese caso usa la versión local y solo sube el APK como artefacto. Si lo lanzas sobre una etiqueta `vX.Y.Z`, también crea la release.
- Guarda una copia de seguridad de `release-signing/`. Si se pierde la clave, no podrás actualizar la app instalada.
