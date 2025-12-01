import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import com.itextpdf.kernel.pdf.*;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.file.Path;
import java.nio.file.Files;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Integration Tests für PdfInfoDisplay mit echten PDF-Objekten.
 */
public class PdfInfoDisplayIT {
    
    @Test
    void testDisplayCompleteZugferdPdfIntegration(@TempDir Path tempDir) throws Exception {
        // Erstelle vollständiges ZUGFeRD PDF
        Path pdfPath = tempDir.resolve("zugferd.pdf");
        PdfWriter writer = new PdfWriter(pdfPath.toString());
        PdfDocument pdfDoc = new PdfDocument(writer);
        pdfDoc.addNewPage();
        
        // Embedded File
        byte[] xmlData = "<?xml version=\"1.0\"?><Invoice></Invoice>".getBytes();
        PdfStream embeddedStream = new PdfStream(xmlData);
        embeddedStream.put(PdfName.Type, PdfName.EmbeddedFile);
        embeddedStream.put(PdfName.Subtype, new PdfName("text/xml"));
        
        PdfDictionary params = new PdfDictionary();
        params.put(PdfName.Size, new PdfNumber(xmlData.length));
        embeddedStream.put(PdfName.Params, params);
        embeddedStream.makeIndirect(pdfDoc);
        
        PdfDictionary efDict = new PdfDictionary();
        efDict.put(PdfName.F, embeddedStream);
        efDict.put(new PdfName("UF"), embeddedStream);
        
        PdfDictionary fileSpec = new PdfDictionary();
        fileSpec.put(PdfName.Type, PdfName.Filespec);
        fileSpec.put(PdfName.F, new PdfString("factur-x.xml"));
        fileSpec.put(new PdfName("UF"), new PdfString("factur-x.xml"));
        fileSpec.put(PdfName.EF, efDict);
        fileSpec.put(new PdfName("AFRelationship"), new PdfName("Data"));
        fileSpec.put(PdfName.Desc, new PdfString("Factur-X Invoice"));
        fileSpec.makeIndirect(pdfDoc);
        
        PdfArray namesArray = new PdfArray();
        namesArray.add(new PdfString("factur-x.xml"));
        namesArray.add(fileSpec);
        
        PdfDictionary embeddedFiles = new PdfDictionary();
        embeddedFiles.put(PdfName.Names, namesArray);
        
        PdfDictionary names = new PdfDictionary();
        names.put(PdfName.EmbeddedFiles, embeddedFiles);
        
        PdfArray afArray = new PdfArray();
        afArray.add(fileSpec);
        
        PdfDictionary catalog = pdfDoc.getCatalog().getPdfObject();
        catalog.put(PdfName.Names, names);
        catalog.put(new PdfName("AF"), afArray);
        
        // XMP Metadaten
        XmpMetadataManager xmpManager = new XmpMetadataManager();
        xmpManager.createZugferdXmpMetadata(pdfDoc);
        
        pdfDoc.close();
        
        // Display Info
        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
        PrintStream originalOut = System.out;
        System.setOut(new PrintStream(outputStream, true, "UTF-8"));
        
        try {
            PdfReader reader = new PdfReader(pdfPath.toString());
            PdfDocument readDoc = new PdfDocument(reader);
            
            PdfInfoDisplay display = new PdfInfoDisplay();
            display.displayAllInfo(readDoc, pdfPath.toString());
            
            readDoc.close();
            
            String output = outputStream.toString();
            
            // Verifiziere Output
            assertTrue(output.contains("=== PDF Analyse ==="));
            assertTrue(output.contains("factur-x.xml"));
            assertTrue(output.contains("Type: Filespec"));
            assertTrue(output.contains("AFRelationship: Data"));
            assertTrue(output.contains("text/xml"));
            assertTrue(output.contains("Factur-X Invoice"));
            assertTrue(output.contains("MD5 Checksum"));
            assertTrue(output.contains("AF Array im Catalog gefunden (1 Eintraege)"));
            assertTrue(output.contains("PDF/A Part: 3"));
            assertTrue(output.contains("PDF/A Conformance: A"));
            assertTrue(output.contains("DocumentFileName: factur-x.xml"));
            assertTrue(output.contains("Version: 1.0"));
            assertTrue(output.contains("ConformanceLevel: EN 16931"));
            
        } finally {
            System.setOut(originalOut);
        }
    }
    
    @Test
    void testDisplayPdfWithNoNamesTreeIntegration(@TempDir Path tempDir) throws Exception {
        // PDF ohne Names Tree
        Path pdfPath = tempDir.resolve("no-names.pdf");
        PdfWriter writer = new PdfWriter(pdfPath.toString());
        PdfDocument pdfDoc = new PdfDocument(writer);
        pdfDoc.addNewPage();
        pdfDoc.close();
        
        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
        PrintStream originalOut = System.out;
        System.setOut(new PrintStream(outputStream));
        
        try {
            PdfReader reader = new PdfReader(pdfPath.toString());
            PdfDocument readDoc = new PdfDocument(reader);
            
            PdfInfoDisplay display = new PdfInfoDisplay();
            display.displayAllInfo(readDoc, pdfPath.toString());
            
            readDoc.close();
            
            String output = outputStream.toString();
            assertTrue(output.contains("Keine Names Dictionary gefunden"));
            
        } finally {
            System.setOut(originalOut);
        }
    }
}
