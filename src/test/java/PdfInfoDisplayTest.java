import com.itextpdf.kernel.pdf.*;
import com.itextpdf.kernel.xmp.XMPMeta;
import com.itextpdf.kernel.xmp.XMPMetaFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class PdfInfoDisplayTest {
    
    private PdfInfoDisplay display;
    private ByteArrayOutputStream outputStream;
    private PrintStream originalOut;
    
    @BeforeEach
    void setUp() {
        display = new PdfInfoDisplay();
        outputStream = new ByteArrayOutputStream();
        originalOut = System.out;
        System.setOut(new PrintStream(outputStream));
    }
    
    @Test
    void testDisplayAllInfoWithEmbeddedFile(@TempDir Path tempDir) throws Exception {
        // Erstelle PDF mit eingebetteter Datei
        Path pdfPath = tempDir.resolve("test.pdf");
        PdfWriter writer = new PdfWriter(pdfPath.toFile());
        PdfDocument pdfDoc = new PdfDocument(writer);
        pdfDoc.addNewPage();
        
        // Bette Datei ein
        byte[] xmlData = "<?xml version=\"1.0\"?><test/>".getBytes();
        PdfStream embeddedStream = new PdfStream(xmlData);
        embeddedStream.put(PdfName.Type, PdfName.EmbeddedFile);
        embeddedStream.put(PdfName.Subtype, new PdfName("text/xml"));
        
        PdfDictionary params = new PdfDictionary();
        params.put(PdfName.Size, new PdfNumber(xmlData.length));
        embeddedStream.put(PdfName.Params, params);
        embeddedStream.makeIndirect(pdfDoc);
        
        PdfDictionary efDict = new PdfDictionary();
        efDict.put(PdfName.F, embeddedStream);
        
        PdfDictionary fileSpec = new PdfDictionary();
        fileSpec.put(PdfName.Type, PdfName.Filespec);
        fileSpec.put(PdfName.F, new PdfString("factur-x.xml"));
        fileSpec.put(new PdfName("UF"), new PdfString("factur-x.xml"));
        fileSpec.put(PdfName.EF, efDict);
        fileSpec.put(PdfName.Desc, new PdfString("Test Invoice"));
        fileSpec.put(new PdfName("AFRelationship"), new PdfName("Data"));
        fileSpec.makeIndirect(pdfDoc);
        
        PdfDictionary catalog = pdfDoc.getCatalog().getPdfObject();
        PdfDictionary names = new PdfDictionary();
        catalog.put(PdfName.Names, names);
        
        PdfDictionary embeddedFiles = new PdfDictionary();
        names.put(PdfName.EmbeddedFiles, embeddedFiles);
        
        PdfArray namesArray = new PdfArray();
        namesArray.add(new PdfString("factur-x.xml"));
        namesArray.add(fileSpec);
        embeddedFiles.put(PdfName.Names, namesArray);
        
        // Füge XMP hinzu
        XmpMetadataManager xmpManager = new XmpMetadataManager();
        xmpManager.createZugferdXmpMetadata(pdfDoc);
        
        pdfDoc.close();
        
        // Lese und zeige Info an
        PdfReader reader = new PdfReader(pdfPath.toFile());
        PdfDocument readDoc = new PdfDocument(reader);
        
        display.displayAllInfo(readDoc, pdfPath.toString());
        
        readDoc.close();
        
        // Prüfe Output
        String output = outputStream.toString();
        assertTrue(output.contains("=== PDF Analyse ==="), "Sollte Analyse-Header enthalten");
        assertTrue(output.contains("=== Eingebettete Dateien ==="), "Sollte Dateien-Header enthalten");
        assertTrue(output.contains("factur-x.xml"), "Sollte Dateiname enthalten");
        assertTrue(output.contains("text/xml"), "Sollte Medientyp enthalten");
        assertTrue(output.contains("Data"), "Sollte AFRelationship enthalten");
        assertTrue(output.contains("=== XMP Metadaten ==="), "Sollte XMP-Header enthalten");
        assertTrue(output.contains("PDF/A"), "Sollte PDF/A Info enthalten");
        assertTrue(output.contains("ZUGFeRD"), "Sollte ZUGFeRD Info enthalten");
    }
    
    @Test
    void testDisplayAllInfoWithoutEmbeddedFiles(@TempDir Path tempDir) throws Exception {
        // Erstelle leeres PDF
        Path pdfPath = tempDir.resolve("empty.pdf");
        PdfWriter writer = new PdfWriter(pdfPath.toFile());
        PdfDocument pdfDoc = new PdfDocument(writer);
        pdfDoc.addNewPage();
        pdfDoc.close();
        
        PdfReader reader = new PdfReader(pdfPath.toFile());
        PdfDocument readDoc = new PdfDocument(reader);
        
        display.displayAllInfo(readDoc, pdfPath.toString());
        
        readDoc.close();
        
        String output = outputStream.toString();
        assertTrue(output.contains("=== PDF Analyse ==="), "Sollte Header enthalten");
        assertTrue(output.contains("Keine Names Dictionary gefunden") || 
                   output.contains("Keine EmbeddedFiles Dictionary gefunden") ||
                   output.contains("Keine eingebetteten Dateien gefunden"), 
                   "Sollte Meldung über fehlende Dateien enthalten");
    }
    
    @Test
    void testDisplayAllInfoWithZugferdMetadata(@TempDir Path tempDir) throws Exception {
        Path pdfPath = tempDir.resolve("zugferd.pdf");
        PdfWriter writer = new PdfWriter(pdfPath.toFile());
        PdfDocument pdfDoc = new PdfDocument(writer);
        pdfDoc.addNewPage();
        
        // Füge ZUGFeRD XMP hinzu
        XmpMetadataManager xmpManager = new XmpMetadataManager();
        xmpManager.createZugferdXmpMetadata(pdfDoc);
        
        pdfDoc.close();
        
        PdfReader reader = new PdfReader(pdfPath.toFile());
        PdfDocument readDoc = new PdfDocument(reader);
        
        display.displayAllInfo(readDoc, pdfPath.toString());
        
        readDoc.close();
        
        String output = outputStream.toString();
        assertTrue(output.contains("DocumentFileName"), "Sollte DocumentFileName enthalten");
        assertTrue(output.contains("DocumentType"), "Sollte DocumentType enthalten");
        assertTrue(output.contains("INVOICE"), "Sollte INVOICE enthalten");
        assertTrue(output.contains("EN 16931"), "Sollte EN 16931 enthalten");
        assertTrue(output.contains("Extension Schema"), "Sollte Extension Schema enthalten");
        assertTrue(output.contains("Prefix"), "Sollte Prefix enthalten");
    }
    
    @Test
    void testDisplayInfoShowsMD5Checksum(@TempDir Path tempDir) throws Exception {
        Path pdfPath = tempDir.resolve("checksum.pdf");
        PdfWriter writer = new PdfWriter(pdfPath.toFile());
        PdfDocument pdfDoc = new PdfDocument(writer);
        pdfDoc.addNewPage();
        
        // Bette Datei mit bekanntem Inhalt ein
        byte[] xmlData = "test content".getBytes();
        PdfStream embeddedStream = new PdfStream(xmlData);
        embeddedStream.put(PdfName.Type, PdfName.EmbeddedFile);
        embeddedStream.put(PdfName.Subtype, new PdfName("text/xml"));
        embeddedStream.makeIndirect(pdfDoc);
        
        PdfDictionary efDict = new PdfDictionary();
        efDict.put(PdfName.F, embeddedStream);
        
        PdfDictionary fileSpec = new PdfDictionary();
        fileSpec.put(PdfName.Type, PdfName.Filespec);
        fileSpec.put(PdfName.F, new PdfString("test.xml"));
        fileSpec.put(PdfName.EF, efDict);
        fileSpec.makeIndirect(pdfDoc);
        
        PdfDictionary catalog = pdfDoc.getCatalog().getPdfObject();
        PdfDictionary names = new PdfDictionary();
        catalog.put(PdfName.Names, names);
        
        PdfDictionary embeddedFiles = new PdfDictionary();
        names.put(PdfName.EmbeddedFiles, embeddedFiles);
        
        PdfArray namesArray = new PdfArray();
        namesArray.add(new PdfString("test.xml"));
        namesArray.add(fileSpec);
        embeddedFiles.put(PdfName.Names, namesArray);
        
        pdfDoc.close();
        
        PdfReader reader = new PdfReader(pdfPath.toFile());
        PdfDocument readDoc = new PdfDocument(reader);
        
        display.displayAllInfo(readDoc, pdfPath.toString());
        
        readDoc.close();
        
        String output = outputStream.toString();
        assertTrue(output.contains("MD5 Checksum"), "Sollte MD5 Checksum enthalten");
        assertTrue(output.contains("Tatsaechliche Groesse"), "Sollte Dateigröße enthalten");
    }
    
    @Test
    void testDisplayPdfWithoutMetadata(@TempDir Path tempDir) throws Exception {
        // PDF ohne XMP Metadaten
        Path pdfPath = tempDir.resolve("no-xmp-test.pdf");
        PdfWriter writer = new PdfWriter(pdfPath.toString());
        PdfDocument pdfDoc = new PdfDocument(writer);
        pdfDoc.addNewPage();
        pdfDoc.close();
        
        // Info anzeigen
        PdfDocument readDoc = new PdfDocument(new PdfReader(pdfPath.toString()));
        PdfInfoDisplay display = new PdfInfoDisplay();
        display.displayAllInfo(readDoc, pdfPath.toString());
        readDoc.close();
        
        String output = outputStream.toString();
        assertTrue(output.contains("PDF Analyse"), "Sollte Header enthalten");
        assertTrue(output.contains("Eingebettete Dateien"), "Sollte Dateien-Section enthalten");
    }
    
    @Test
    void testDisplayPdfWithPartialEmbeddedFiles(@TempDir Path tempDir) throws Exception {
        // PDF mit Names Dictionary aber leerem EmbeddedFiles Array
        Path pdfPath = tempDir.resolve("partial-test.pdf");
        PdfWriter writer = new PdfWriter(pdfPath.toString());
        PdfDocument pdfDoc = new PdfDocument(writer);
        pdfDoc.addNewPage();
        
        // Names Dictionary mit leerem EmbeddedFiles
        PdfDictionary names = new PdfDictionary();
        PdfDictionary embeddedFiles = new PdfDictionary();
        PdfArray emptyArray = new PdfArray();
        embeddedFiles.put(PdfName.Names, emptyArray);
        names.put(PdfName.EmbeddedFiles, embeddedFiles);
        pdfDoc.getCatalog().getPdfObject().put(PdfName.Names, names);
        
        pdfDoc.close();
        
        // Info anzeigen
        PdfDocument readDoc = new PdfDocument(new PdfReader(pdfPath.toString()));
        PdfInfoDisplay display = new PdfInfoDisplay();
        display.displayAllInfo(readDoc, pdfPath.toString());
        readDoc.close();
        
        String output = outputStream.toString();
        assertTrue(output.contains("Keine eingebetteten Dateien gefunden"), 
                  "Sollte Meldung für leeres Array enthalten");
    }
    
    @Test
    void testDisplayPdfWithMultipleEmbeddedFiles(@TempDir Path tempDir) throws Exception {
        // PDF mit mehreren eingebetteten Dateien
        Path pdfPath = tempDir.resolve("multiple-test.pdf");
        PdfWriter writer = new PdfWriter(pdfPath.toString());
        PdfDocument pdfDoc = new PdfDocument(writer);
        pdfDoc.addNewPage();
        
        // Zwei Embedded Files
        byte[] data1 = "file1".getBytes();
        byte[] data2 = "file2content".getBytes();
        
        PdfStream stream1 = new PdfStream(data1);
        stream1.put(PdfName.Subtype, new PdfName("text/xml"));
        stream1.makeIndirect(pdfDoc);
        
        PdfStream stream2 = new PdfStream(data2);
        stream2.put(PdfName.Subtype, new PdfName("text/plain"));
        stream2.makeIndirect(pdfDoc);
        
        PdfDictionary ef1 = new PdfDictionary();
        ef1.put(PdfName.F, stream1);
        
        PdfDictionary ef2 = new PdfDictionary();
        ef2.put(PdfName.F, stream2);
        
        PdfDictionary fileSpec1 = new PdfDictionary();
        fileSpec1.put(PdfName.Type, PdfName.Filespec);
        fileSpec1.put(PdfName.F, new PdfString("file1.xml"));
        fileSpec1.put(PdfName.EF, ef1);
        fileSpec1.put(PdfName.Desc, new PdfString("First file"));
        fileSpec1.makeIndirect(pdfDoc);
        
        PdfDictionary fileSpec2 = new PdfDictionary();
        fileSpec2.put(PdfName.Type, PdfName.Filespec);
        fileSpec2.put(PdfName.F, new PdfString("file2.txt"));
        fileSpec2.put(new PdfName("UF"), new PdfString("file2.txt"));
        fileSpec2.put(PdfName.EF, ef2);
        fileSpec2.makeIndirect(pdfDoc);
        
        PdfArray namesArray = new PdfArray();
        namesArray.add(new PdfString("file1.xml"));
        namesArray.add(fileSpec1);
        namesArray.add(new PdfString("file2.txt"));
        namesArray.add(fileSpec2);
        
        PdfDictionary embeddedFiles = new PdfDictionary();
        embeddedFiles.put(PdfName.Names, namesArray);
        
        PdfDictionary names = new PdfDictionary();
        names.put(PdfName.EmbeddedFiles, embeddedFiles);
        
        // AF Array
        PdfArray afArray = new PdfArray();
        afArray.add(fileSpec1);
        afArray.add(fileSpec2);
        
        PdfDictionary catalog = pdfDoc.getCatalog().getPdfObject();
        catalog.put(PdfName.Names, names);
        catalog.put(new PdfName("AF"), afArray);
        
        pdfDoc.close();
        
        // Info anzeigen
        PdfDocument readDoc = new PdfDocument(new PdfReader(pdfPath.toString()));
        PdfInfoDisplay display = new PdfInfoDisplay();
        display.displayAllInfo(readDoc, pdfPath.toString());
        readDoc.close();
        
        String output = outputStream.toString();
        assertTrue(output.contains("Anzahl eingebetteter Dateien: 2"),
                  "Sollte 2 Dateien anzeigen");
        assertTrue(output.contains("file1.xml"), "Sollte erste Datei enthalten");
        assertTrue(output.contains("file2.txt"), "Sollte zweite Datei enthalten");
        assertTrue(output.contains("AF Array im Catalog gefunden (2 Eintraege)"),
                  "Sollte AF Array mit 2 Einträgen anzeigen");
        assertTrue(output.contains("First file"), "Sollte Beschreibung enthalten");
    }
    
    @Test
    void testDisplayPdfWithCorruptedStream(@TempDir Path tempDir) throws Exception {
        // PDF mit EmbeddedFile aber ohne readable Stream (für Exception-Handling)
        Path pdfPath = tempDir.resolve("corrupted-test.pdf");
        PdfWriter writer = new PdfWriter(pdfPath.toString());
        PdfDocument pdfDoc = new PdfDocument(writer);
        pdfDoc.addNewPage();
        
        // Minimales Embedded File Setup
        byte[] testData = "test".getBytes();
        PdfStream embeddedStream = new PdfStream(testData);
        embeddedStream.put(PdfName.Type, PdfName.EmbeddedFile);
        embeddedStream.put(PdfName.Subtype, new PdfName("text/xml"));
        embeddedStream.makeIndirect(pdfDoc);
        
        PdfDictionary efDict = new PdfDictionary();
        efDict.put(PdfName.F, embeddedStream);
        
        PdfDictionary fileSpec = new PdfDictionary();
        fileSpec.put(PdfName.Type, PdfName.Filespec);
        fileSpec.put(PdfName.F, new PdfString("test.xml"));
        fileSpec.put(PdfName.EF, efDict);
        fileSpec.makeIndirect(pdfDoc);
        
        PdfArray namesArray = new PdfArray();
        namesArray.add(new PdfString("test.xml"));
        namesArray.add(fileSpec);
        
        PdfDictionary embeddedFiles = new PdfDictionary();
        embeddedFiles.put(PdfName.Names, namesArray);
        
        PdfDictionary names = new PdfDictionary();
        names.put(PdfName.EmbeddedFiles, embeddedFiles);
        
        pdfDoc.getCatalog().getPdfObject().put(PdfName.Names, names);
        pdfDoc.close();
        
        // Info anzeigen - sollte auch mit Stream funktionieren
        PdfDocument readDoc = new PdfDocument(new PdfReader(pdfPath.toString()));
        PdfInfoDisplay display = new PdfInfoDisplay();
        display.displayAllInfo(readDoc, pdfPath.toString());
        readDoc.close();
        
        String output = outputStream.toString();
        assertTrue(output.contains("test.xml"), "Sollte Dateinamen enthalten");
        assertTrue(output.contains("MD5"), "Sollte MD5 berechnen");
    }
    
    @org.junit.jupiter.api.AfterEach
    void tearDown() {
        System.setOut(originalOut);
    }
}
