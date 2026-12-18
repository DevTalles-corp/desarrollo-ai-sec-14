---
description: Revisa los cambios sin commitear o un commit.
agent: reviewer
---

OBJETIVO
Revisá los cambios que selecciona `$ARGUMENTS` y mostrá el informe.

CONTEXTO
- El argumento opcional `$ARGUMENTS`.
- Las skills de `.agents/skills/`.

DECISIONES
- Si `$ARGUMENTS` está vacío, revisá los cambios sin commitear.
- Si `$ARGUMENTS` es el hash de un commit del repositorio, revisá ese commit.
- Si `$ARGUMENTS` no es el hash de un commit del repositorio, frená y avisá, sin revisar nada.

LÍMITES
- Revisá únicamente los cambios seleccionados por `$ARGUMENTS`.

SI FALTA ALGO
Si no podés leer los cambios seleccionados, frená y avisá.

VERIFICACIÓN
Mostrá el informe de revisión.
