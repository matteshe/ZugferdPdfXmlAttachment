# ZUGFeRD PDF/A-3 Embedder

Java-Anwendung zum Einbetten von ZUGFeRD/Factur-X XML-Rechnungsdaten in PDF/A-3 Dokumente.

## Beschreibung

Dieses Programm nimmt ein bestehendes PDF/A-3 Dokument und bettet eine ZUGFeRD-konforme XML-Rechnung ein. Die resultierende Datei erfüllt die Anforderungen für elektronische Rechnungen nach dem EN 16931 Standard.

## Funktionen

- Einbetten von ZUGFeRD XML-Daten in PDF/A-3 Dokumente
- Automatisches Hinzufügen von XMP-Metadaten für ZUGFeRD/Factur-X
- Unterstützung für EN 16931 Conformance Level
- Korrekte PDF/A-3 Struktur mit Names Tree und AF Array
- Validierung durch gängige E-Rechnungs-Checker

## Voraussetzungen

- Java 11 oder höher
- Maven 3.6 oder höher
- Ein PDF/A-3 konformes Eingabe-PDF
- Eine ZUGFeRD-konforme XML-Datei

## Installation

```bash
git clone <repository-url>
cd pdfattachment
mvn clean install
```

## Verwendung

Das Programm unterstützt folgende Modi:

### Modi

1. **Einbetten-Modus**: Bettet ZUGFeRD XML in PDF ein
2. **Metadaten-Modus**: Aktualisiert nur XMP-Metadaten (ohne XML)
3. **Info-Modus**: Zeigt Informationen über eingebettete Dateien an

### Parameter

- `-pdf <input.pdf>` - Das Quell-PDF (muss PDF/A-3 konform sein) **[erforderlich]**
- `-xml <invoice.xml>` - Die ZUGFeRD XML-Rechnung **[optional]**
- `-o <output.pdf>` - Die Ausgabe-Datei **[erforderlich für Einbetten/Metadaten-Modus]**
- `-info` - Zeigt Informationen über FileSpec Dictionaries an **[optional]**

### Beispiele

**Mit XML-Einbettung:**
```bash
mvn exec:java -D"exec.args=-pdf E-Rechnung.pdf -xml zugferd-invoice.xml -o rechnung-pdfa3.pdf"
```

**Nur XMP-Metadaten aktualisieren (ohne XML):**
```bash
mvn exec:java -D"exec.args=-pdf E-Rechnung.pdf -o output.pdf"
```

Dieser Modus:
- Ersetzt XMP-Metadaten komplett durch neue ZUGFeRD-konforme Metadaten
- Benennt eingebettete Datei auf `factur-x.xml` um (falls anders benannt)
- Korrigiert Medientyp auf `text/xml` (falls falsch)

**Informationen über eingebettete Dateien anzeigen:**
```bash
java -cp "target/classes;..." ZugferdPdfA3Embedder -pdf rechnung-pdfa3.pdf -info
```

Oder verwenden Sie das mitgelieferte PowerShell-Hilfsskript:
```powershell
.\run-info.ps1 -pdf rechnung-pdfa3.pdf -info
```

### PowerShell

Bei Pfaden mit Leerzeichen in PowerShell:

```powershell
mvn exec:java -D"exec.args=-pdf 'C:\Pfad\input.pdf' -xml 'C:\Pfad\invoice.xml' -o 'C:\Pfad\output.pdf'"
```

## Dateistruktur

```
pdfattachment/
├── src/
│   └── main/
│       └── java/
│           ├── ZugferdPdfA3Embedder.java  (CLI & Main)
│           ├── PdfEmbedder.java           (Business Logic)
│           ├── XmpMetadataManager.java    (XMP Metadaten)
│           └── PdfInfoDisplay.java        (Info-Anzeige)
├── pom.xml
├── E-Rechnung.pdf (Eingabe)
├── zugferd-invoice.xml (Eingabe)
└── rechnung-pdfa3.pdf (Ausgabe)
```

## Architektur

Das Projekt ist in vier spezialisierte Klassen aufgeteilt:

- **ZugferdPdfA3Embedder**: CLI-Interface und Hauptklasse
- **PdfEmbedder**: Geschäftslogik für XML-Einbettung und Metadaten-Update
- **XmpMetadataManager**: Erstellung und Verwaltung von ZUGFeRD XMP-Metadaten
- **PdfInfoDisplay**: Anzeige von FileSpec und XMP-Informationen

## Tests und Code Coverage

Das Projekt verfügt über umfassende Unit Tests und Integration Tests mit JUnit 5, Mockito und JaCoCo:

### Test-Struktur

Das Projekt unterscheidet zwischen **Unit Tests** (schnelle Tests mit Mocks) und **Integration Tests** (umfassende Tests mit echten PDF-Objekten):

#### Unit Tests (*Test.java)
Laufen bei `mvn test` und Pre-Commit:
- **XmpMetadataManagerTest**: 3 Tests für XMP-Metadaten-Erstellung
- **PdfEmbedderTest**: 3 Tests für XML-Einbettung und Metadaten-Update (mit Mockito)
- **PdfInfoDisplayTest**: 8 Tests für Informationsanzeige (mit Mockito)
- **ZugferdPdfA3EmbedderTest**: 3 Tests für CLI-Integration

**Gesamt**: 17 Unit Tests

**Mockito-Verwendung:**
- Unit Tests verwenden Mockito-Mocks statt echter PDF-Objekte
- Schnelle Ausführung ohne Datei-I/O
- Fokus auf isoliertes Testen der Geschäftslogik
- `@ExtendWith(MockitoExtension.class)` und `@Mock` Annotationen

#### Integration Tests (*IT.java)
Laufen nur bei `mvn verify` (Pre-Commit Hook):
- **PdfEmbedderIT**: 3 Integration Tests mit echten PDFs
  - Vollständiger XML-Embedding-Workflow
  - Metadaten-Korrektur-Workflow
  - End-to-End-Workflow
- **PdfInfoDisplayIT**: 2 Integration Tests
  - Komplettes ZUGFeRD PDF mit Validierung
  - PDF ohne Names Tree

**Gesamt**: 5 Integration Tests

**Integration Tests verwenden:**
- Echte PDF-Objekte mit `PdfWriter` und `PdfReader`
- Tatsächliche Datei-I/O mit temporären Verzeichnissen (`@TempDir`)
- End-to-End-Validierung der PDF/A-3 und ZUGFeRD-Konformität

### Tests ausführen

**Nur Unit Tests (schnell):**
```bash
mvn test
```

**Alle Tests inkl. Integration Tests:**
```bash
mvn verify
```

**Einzelne Test-Klasse ausführen:**
```bash
mvn test -Dtest=PdfEmbedderTest
```

### Coverage-Report generieren

```bash
mvn clean verify jacoco:report
```

Der HTML-Report wird generiert unter: `target/site/jacoco/index.html`

### Coverage-Ziele

- **Mindestabdeckung**: 80% Line Coverage (konfiguriert in JaCoCo)
- **Aktuell erreicht**: >80% Line Coverage
- **Alle 4 Klassen** haben Testabdeckung
- **Coverage-Check**: Automatisch bei `mvn verify` (blockiert Build bei <80%)

### Pre-Commit Hook

Das Projekt nutzt einen Git Pre-Commit Hook, der automatisch Tests und Coverage prüft:

```bash
# Hook installiert in: .git/hooks/pre-commit (Bash)
# Hook installiert in: .git/hooks/pre-commit.ps1 (PowerShell)
```

**Funktionsweise:**
- Führt `mvn verify` vor jedem Commit aus
- Blockiert Commit wenn Tests fehlschlagen oder Coverage <80%
- Kann mit `git commit --no-verify` umgangen werden

**Dokumentation:** Siehe [PRE-COMMIT-HOOK.md](PRE-COMMIT-HOOK.md)

### Dependencies

- **JUnit 5** (5.10.1): Test-Framework
- **Mockito** (5.7.0): Mocking-Framework für Unit Tests
- **JaCoCo** (0.8.11): Coverage-Tool
- **Maven Surefire** (3.2.2): Unit Test Runner (excludes *IT.java)
- **Maven Failsafe** (3.2.2): Integration Test Runner (includes *IT.java)

## Parameter-Übersicht

| Parameter | Erforderlich | Beschreibung | Beispiel |
|-----------|--------------|--------------|----------|
| `-pdf` | Ja | Eingabe-PDF-Datei (PDF/A-3 konform) | `E-Rechnung.pdf` |
| `-xml` | Nein | ZUGFeRD XML-Rechnungsdatei | `zugferd-invoice.xml` |
| `-o` | Ja* | Ausgabe-PDF-Datei | `rechnung-pdfa3.pdf` |
| `-info` | Nein | Zeigt Informationen über eingebettete Dateien | - |

\* Nicht erforderlich im Info-Modus

### Info-Modus Details

Der `-info` Parameter zeigt folgende Informationen an:

**Eingebettete Dateien:**
- Anzahl eingebetteter Dateien
- Dateinamen (F und UF)
- Beschreibung (Desc)
- AFRelationship
- MIME-Typ (Subtype)
- Dateigröße (komprimiert und unkomprimiert)
- ModDate (Änderungsdatum)
- MD5 Checksum
- AF Array im Catalog

**XMP Metadaten:**
- PDF/A Informationen (Part, Conformance)
- ZUGFeRD/Factur-X Properties (DocumentFileName, DocumentType, Version, ConformanceLevel)
- ZUGFeRD Extension Schema (Schema Name, Namespace URI, Prefix)
- Dublin Core Metadaten (Title, Creator, Subject)
- XMP Basic Metadaten (CreateDate, ModifyDate, CreatorTool)

**Hinweis zur Konsolen-Ausgabe:**
- Die Ausgabe verwendet ASCII-Zeichen (ae, oe, ue) statt Umlauten für bessere Windows-Konsolen-Kompatibilität
- Bei Verwendung von Windows Terminal oder VS Code werden die Zeichen korrekt dargestellt
- Alternative: Ausgabe in Datei umleiten: `.\run-info.ps1 -pdf file.pdf -info | Out-File -Encoding UTF8 output.txt`

## Technische Details

### Verwendete Bibliotheken

- iText 7.2.5 (kernel und pdfa Module)
- SLF4J 2.0.9 für Logging

### ZUGFeRD Spezifikation

- Profile: EN 16931
- Version: 1.0
- Namespace: `urn:factur-x:pdfa:CrossIndustryDocument:invoice:1p0#`
- Dateiname: `factur-x.xml`
- AFRelationship: **Data** (gemäß Factur-X 1.07.2 Spezifikation)

### PDF/A-3 Konformität

- Part: 3
- Conformance Level: A
- Embedded File: text/xml MIME-Type
- XMP Extension Schema für ZUGFeRD

## Validierung

Die generierten PDFs können mit folgenden Tools validiert werden:

- https://www.e-rechnungs-checker.de/
- VeraPDF für PDF/A-3 Konformität
- Valitool für ZUGFeRD-Validierung

## Fehlerbehebung

### "Keine E-Rechnung gefunden"
- Prüfe, ob die XML-Datei dem EN 16931 Standard entspricht
- Stelle sicher, dass alle Pflichtfelder vorhanden sind (z.B. BuyerReference)

### "XMP-Metadaten fehlerhaft"
- Das Programm erstellt automatisch korrekte XMP-Metadaten
- Vorhandene XMP-Daten werden komplett durch neue ersetzt (verhindert Inkonsistenzen)

### "PDF/A-3 Validierung fehlgeschlagen"
- Das Eingabe-PDF muss bereits PDF/A-3 konform sein
- Nutze Tools wie Adobe Preflight zur Vorvalidierung

### Umlaute werden in der Konsole falsch dargestellt
- Das ist eine bekannte Windows-Konsolen-Einschränkung
- Die Anwendung verwendet ASCII-Ersatzzeichen (ae, oe, ue, ss) für maximale Kompatibilität
- Für UTF-8-Ausgabe: Verwenden Sie Windows Terminal oder leiten Sie die Ausgabe in eine Datei um
- PowerShell-Encoding: Das Skript `run-info.ps1` konfiguriert automatisch UTF-8 (Codepage 65001)

## Lizenz

[Lizenz hier einfügen]

## Autor

[Autor hier einfügen]

## Version

1.0-SNAPSHOT
