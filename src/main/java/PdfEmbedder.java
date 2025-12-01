import com.itextpdf.kernel.pdf.*;
import java.nio.file.Files;
import java.nio.file.Paths;

/**
 * Bettet ZUGFeRD XML-Dateien in PDF/A-3 Dokumente ein.
 */
public class PdfEmbedder {
    
    private static final String FACTURX_FILENAME = "factur-x.xml";
    private static final String TEXT_XML_MIMETYPE = "text/xml";
    
    private final XmpMetadataManager xmpManager;
    
    public PdfEmbedder() {
        this.xmpManager = new XmpMetadataManager();
    }
    
    /**
     * Bettet eine XML-Datei in ein PDF ein und fügt ZUGFeRD-Metadaten hinzu.
     * 
     * @param pdfDoc Das PDF-Dokument
     * @param xmlPath Pfad zur XML-Datei
     * @throws Exception bei Fehlern
     */
    public void embedXml(PdfDocument pdfDoc, String xmlPath) throws Exception {
        // XMP-Metadaten für ZUGFeRD/Factur-X hinzufügen
        xmpManager.createZugferdXmpMetadata(pdfDoc);
        
        // XML-Datei einlesen
        byte[] xmlData = Files.readAllBytes(Paths.get(xmlPath));
        
        // Embedded File Stream erstellen
        PdfStream embeddedFileStream = createEmbeddedFileStream(pdfDoc, xmlData);
        
        // FileSpec Dictionary erstellen
        PdfDictionary fileSpec = createFileSpec(pdfDoc, embeddedFileStream);
        
        // In PDF registrieren
        registerEmbeddedFile(pdfDoc, fileSpec);
    }
    
    /**
     * Aktualisiert nur die Metadaten eines bestehenden PDFs.
     * Benennt eingebettete Datei auf factur-x.xml um und korrigiert Medientyp.
     * 
     * @param pdfDoc Das PDF-Dokument
     * @throws Exception bei Fehlern
     */
    public void updateMetadataOnly(PdfDocument pdfDoc) throws Exception {
        // Alte XMP komplett durch neue ersetzen
        xmpManager.createZugferdXmpMetadata(pdfDoc);
        
        // Ändere Dateinamen im FileSpec auf factur-x.xml
        PdfDictionary catalog = pdfDoc.getCatalog().getPdfObject();
        PdfDictionary names = catalog.getAsDictionary(PdfName.Names);
        
        if (names != null) {
            PdfDictionary embeddedFiles = names.getAsDictionary(PdfName.EmbeddedFiles);
            if (embeddedFiles != null) {
                PdfArray namesArray = embeddedFiles.getAsArray(PdfName.Names);
                if (namesArray != null && namesArray.size() >= 2) {
                    updateExistingFileSpec(namesArray);
                }
            }
        }
    }
    
    /**
     * Erstellt einen Embedded File Stream mit XML-Daten.
     */
    private PdfStream createEmbeddedFileStream(PdfDocument pdfDoc, byte[] xmlData) {
        PdfStream embeddedFileStream = new PdfStream(xmlData);
        embeddedFileStream.put(PdfName.Type, PdfName.EmbeddedFile);
        embeddedFileStream.put(PdfName.Subtype, new PdfName(TEXT_XML_MIMETYPE));
        
        // Params Dictionary
        PdfDictionary params = new PdfDictionary();
        params.put(PdfName.Size, new PdfNumber(xmlData.length));
        params.put(PdfName.ModDate, new PdfDate().getPdfObject());
        embeddedFileStream.put(PdfName.Params, params);
        embeddedFileStream.makeIndirect(pdfDoc);
        
        return embeddedFileStream;
    }
    
    /**
     * Erstellt ein FileSpec Dictionary für die eingebettete Datei.
     */
    private PdfDictionary createFileSpec(PdfDocument pdfDoc, PdfStream embeddedFileStream) {
        // EF Dictionary
        PdfDictionary efDict = new PdfDictionary();
        efDict.put(PdfName.F, embeddedFileStream);
        efDict.put(new PdfName("UF"), embeddedFileStream);
        
        // FileSpec Dictionary
        PdfDictionary fileSpec = new PdfDictionary();
        fileSpec.put(PdfName.Type, PdfName.Filespec);
        fileSpec.put(PdfName.F, new PdfString(FACTURX_FILENAME));
        fileSpec.put(new PdfName("UF"), new PdfString(FACTURX_FILENAME));
        fileSpec.put(PdfName.EF, efDict);
        fileSpec.put(new PdfName("AFRelationship"), new PdfName("Data"));
        fileSpec.put(PdfName.Desc, new PdfString("Factur-X Invoice"));
        fileSpec.makeIndirect(pdfDoc);
        
        return fileSpec;
    }
    
    /**
     * Registriert die eingebettete Datei im PDF Catalog.
     */
    private void registerEmbeddedFile(PdfDocument pdfDoc, PdfDictionary fileSpec) {
        PdfDictionary catalog = pdfDoc.getCatalog().getPdfObject();
        
        // Names Tree
        PdfDictionary names = catalog.getAsDictionary(PdfName.Names);
        if (names == null) {
            names = new PdfDictionary();
            catalog.put(PdfName.Names, names);
        }
        
        PdfDictionary embeddedFiles = names.getAsDictionary(PdfName.EmbeddedFiles);
        if (embeddedFiles == null) {
            embeddedFiles = new PdfDictionary();
            names.put(PdfName.EmbeddedFiles, embeddedFiles);
        }
        
        PdfArray namesArray = new PdfArray();
        namesArray.add(new PdfString(FACTURX_FILENAME));
        namesArray.add(fileSpec);
        embeddedFiles.put(PdfName.Names, namesArray);
        
        // AF Array im Katalog
        PdfArray afArray = new PdfArray();
        afArray.add(fileSpec);
        catalog.put(new PdfName("AF"), afArray);
    }
    
    /**
     * Aktualisiert einen bestehenden FileSpec mit factur-x.xml Namen und korrektem Medientyp.
     */
    private void updateExistingFileSpec(PdfArray namesArray) {
        // Prüfe den Namen im Names Array
        PdfString firstName = namesArray.getAsString(0);
        if (firstName != null && !firstName.getValue().equals(FACTURX_FILENAME)) {
            // Hole den FileSpec
            PdfDictionary fileSpec = namesArray.getAsDictionary(1);
            
            // Ändere den Namen im Names Array
            namesArray.set(0, new PdfString(FACTURX_FILENAME));
            
            // Ändere auch F und UF im FileSpec Dictionary
            if (fileSpec != null) {
                fileSpec.put(PdfName.F, new PdfString(FACTURX_FILENAME));
                fileSpec.put(new PdfName("UF"), new PdfString(FACTURX_FILENAME));
                
                // Setze AFRelationship auf "Data" (Factur-X Standard)
                fileSpec.put(new PdfName("AFRelationship"), new PdfName("Data"));
                
                // Korrigiere Medientyp auf text/xml (falls falsch)
                PdfDictionary ef = fileSpec.getAsDictionary(PdfName.EF);
                if (ef != null) {
                    PdfStream embeddedStream = ef.getAsStream(PdfName.F);
                    if (embeddedStream != null) {
                        embeddedStream.put(PdfName.Subtype, new PdfName(TEXT_XML_MIMETYPE));
                    }
                }
            }
        }
    }
}
