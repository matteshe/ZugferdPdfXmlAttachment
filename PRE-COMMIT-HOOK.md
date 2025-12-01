# Git Pre-Commit Hook Setup

## Installation

Die Pre-Commit Hooks sind bereits installiert in `.git/hooks/`:
- `pre-commit` (Bash/Shell)
- `pre-commit.ps1` (PowerShell)

## Funktionsweise

Vor jedem Commit wird automatisch ausgeführt:
1. `mvn verify`
2. Alle Unit Tests (12 Tests)
3. JaCoCo Coverage-Check (minimum 80%)

**Commit wird nur erlaubt, wenn:**
- ✅ Alle Tests erfolgreich sind
- ✅ Code Coverage >= 80%

## Hook temporär deaktivieren

```bash
# Einzelner Commit ohne Hook
git commit --no-verify -m "message"

# Hook umbenennen (deaktivieren)
mv .git/hooks/pre-commit .git/hooks/pre-commit.disabled

# Hook wieder aktivieren
mv .git/hooks/pre-commit.disabled .git/hooks/pre-commit
```

## Manueller Test

```bash
# Hook manuell testen
.git/hooks/pre-commit
```

oder PowerShell:

```powershell
# Hook manuell testen
.git/hooks/pre-commit.ps1
```

## Hinweis

Der Hook läuft bei jedem Commit. Bei großen Projekten kann dies einige Sekunden dauern.
Aktuell: ~10-12 Sekunden für Tests + Coverage.
