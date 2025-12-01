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
        fileSpec.put(new PdfName("AFRelationship"), new PdfName("Alternative"));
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
        assertTrue(output.contains("Alternative"), "Sollte AFRelationship enthalten");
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
    
    @org.junit.jupiter.api.AfterEach
    void tearDown() {
        System.setOut(originalOut);
    }
}
