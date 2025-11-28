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

1. Platziere deine Dateien im Projektverzeichnis:
   - `E-Rechnung.pdf` - Das Quell-PDF (muss PDF/A-3 konform sein)
   - `zugferd-invoice.xml` - Die ZUGFeRD XML-Rechnung

2. Führe das Programm aus:

```bash
mvn compile exec:java
```

3. Die Ausgabedatei `rechnung-pdfa3.pdf` wird im Projektverzeichnis erstellt.

## Dateistruktur

```
pdfattachment/
├── src/
│   └── main/
│       └── java/
│           └── ZugferdPdfA3Embedder.java
├── pom.xml
├── E-Rechnung.pdf (Eingabe)
├── zugferd-invoice.xml (Eingabe)
└── rechnung-pdfa3.pdf (Ausgabe)
```

## Konfiguration

Die Dateinamen können in der `main()` Methode angepasst werden:

```java
String sourcePdf = "E-Rechnung.pdf";    // Quell-PDF
String dest = "rechnung-pdfa3.pdf";      // Ausgabe-PDF
String xmlPath = "zugferd-invoice.xml";  // ZUGFeRD XML
```

## Technische Details

### Verwendete Bibliotheken

- iText 7.2.5 (kernel und pdfa Module)
- SLF4J 2.0.9 für Logging

### ZUGFeRD Spezifikation

- Profile: EN 16931
- Version: 1.0
- Namespace: `urn:factur-x:pdfa:CrossIndustryDocument:invoice:1p0#`
- Dateiname: `factur-x.xml`
- AFRelationship: Alternative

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
- Bei existierenden XMP-Daten werden diese erweitert

### "PDF/A-3 Validierung fehlgeschlagen"
- Das Eingabe-PDF muss bereits PDF/A-3 konform sein
- Nutze Tools wie Adobe Preflight zur Vorvalidierung

## Lizenz

[Lizenz hier einfügen]

## Autor

[Autor hier einfügen]

## Version

1.0-SNAPSHOT
