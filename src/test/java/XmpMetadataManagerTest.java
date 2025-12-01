import com.itextpdf.kernel.pdf.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class XmpMetadataManagerTest {
    
    private XmpMetadataManager manager;
    
    @BeforeEach
    void setUp() {
        manager = new XmpMetadataManager();
    }
    
    @Test
    void testCreateZugferdXmpMetadata(@TempDir Path tempDir) throws Exception {
        // Erstelle ein leeres PDF
        Path pdfPath = tempDir.resolve("test.pdf");
        PdfWriter writer = new PdfWriter(pdfPath.toFile());
        PdfDocument pdfDoc = new PdfDocument(writer);
        pdfDoc.addNewPage();
        
        // Füge XMP Metadaten hinzu
        manager.createZugferdXmpMetadata(pdfDoc);
        
        pdfDoc.close();
        
        // Lese PDF und prüfe XMP
        PdfReader reader = new PdfReader(pdfPath.toFile());
        PdfDocument readDoc = new PdfDocument(reader);
        
        byte[] xmpMetadata = readDoc.getXmpMetadata();
        assertNotNull(xmpMetadata, "XMP Metadaten sollten vorhanden sein");
        
        String xmpString = new String(xmpMetadata, "UTF-8");
        
        // Prüfe ZUGFeRD Eigenschaften
        assertTrue(xmpString.contains("factur-x.xml"), "DocumentFileName sollte vorhanden sein");
        assertTrue(xmpString.contains("INVOICE"), "DocumentType sollte vorhanden sein");
        assertTrue(xmpString.contains("EN 16931"), "ConformanceLevel sollte vorhanden sein");
        assertTrue(xmpString.contains("pdfaid:part"), "PDF/A Part sollte vorhanden sein");
        assertTrue(xmpString.contains("pdfaid:conformance"), "PDF/A Conformance sollte vorhanden sein");
        
        // Prüfe Extension Schema
        assertTrue(xmpString.contains("ZUGFeRD PDFA Extension Schema"), "Extension Schema sollte vorhanden sein");
        assertTrue(xmpString.contains("urn:factur-x:pdfa:CrossIndustryDocument:invoice:1p0#"), 
                   "Namespace URI sollte vorhanden sein");
        
        readDoc.close();
    }
    
    @Test
    void testXmpMetadataContainsPdfA3Information(@TempDir Path tempDir) throws Exception {
        Path pdfPath = tempDir.resolve("test-pdfa.pdf");
        PdfWriter writer = new PdfWriter(pdfPath.toFile());
        PdfDocument pdfDoc = new PdfDocument(writer);
        pdfDoc.addNewPage();
        
        manager.createZugferdXmpMetadata(pdfDoc);
        pdfDoc.close();
        
        // Lese und verifiziere
        PdfReader reader = new PdfReader(pdfPath.toFile());
        PdfDocument readDoc = new PdfDocument(reader);
        String xmpString = new String(readDoc.getXmpMetadata(), "UTF-8");
        
        // iText normalisiert Tags zu Attributen
        assertTrue(xmpString.contains("pdfaid:part") && xmpString.contains("3"), 
                   "PDF/A Part 3 sollte gesetzt sein");
        assertTrue(xmpString.contains("pdfaid:conformance") && xmpString.contains("A"), 
                   "PDF/A Conformance A sollte gesetzt sein");
        
        readDoc.close();
    }
    
    @Test
    void testXmpMetadataContainsExtensionSchema(@TempDir Path tempDir) throws Exception {
        Path pdfPath = tempDir.resolve("test-extension.pdf");
        PdfWriter writer = new PdfWriter(pdfPath.toFile());
        PdfDocument pdfDoc = new PdfDocument(writer);
        pdfDoc.addNewPage();
        
        manager.createZugferdXmpMetadata(pdfDoc);
        pdfDoc.close();
        
        PdfReader reader = new PdfReader(pdfPath.toFile());
        PdfDocument readDoc = new PdfDocument(reader);
        String xmpString = new String(readDoc.getXmpMetadata(), "UTF-8");
        
        // Prüfe Extension Schema Properties
        assertTrue(xmpString.contains("pdfaExtension:schemas"), "Extension schemas sollte vorhanden sein");
        assertTrue(xmpString.contains("pdfaSchema:schema"), "Schema Name sollte vorhanden sein");
        assertTrue(xmpString.contains("pdfaSchema:namespaceURI"), "Namespace URI sollte vorhanden sein");
        assertTrue(xmpString.contains("pdfaSchema:prefix"), "Prefix sollte vorhanden sein");
        assertTrue(xmpString.contains("pdfaSchema:property"), "Property sollte vorhanden sein");
        
        readDoc.close();
    }
}
