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

- Sube una etiqueta `v*` para crear una release con el APK firmado: `git tag v1.0.1 && git push origin v1.0.1`.
- También puedes lanzar el flujo a mano desde Actions; en ese caso solo sube el APK como artefacto.
- Guarda una copia de seguridad de `release-signing/`. Si se pierde la clave, no podrás actualizar la app instalada.
