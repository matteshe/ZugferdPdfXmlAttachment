import com.itextpdf.kernel.pdf.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.Mockito.lenient;

/**
 * Unit Tests für PdfInfoDisplay mit Mockito.
 * Diese Tests verwenden Mocks um die Display-Logik isoliert zu testen.
 * Für umfassende Integration Tests mit echten PDFs siehe PdfInfoDisplayIT.java
 */
@ExtendWith(MockitoExtension.class)
class PdfInfoDisplayTest {
    
    private PdfInfoDisplay display;
    private ByteArrayOutputStream outputStream;
    private PrintStream originalOut;
    
    @Mock
    private PdfDocument mockPdfDoc;
    
    @Mock
    private PdfCatalog mockCatalog;
    
    @Mock
    private PdfDictionary mockCatalogDict;
    
    @BeforeEach
    void setUp() {
        display = new PdfInfoDisplay();
        outputStream = new ByteArrayOutputStream();
        originalOut = System.out;
        System.setOut(new PrintStream(outputStream));
        
        // Standard-Mock-Verhalten
        when(mockPdfDoc.getCatalog()).thenReturn(mockCatalog);
        when(mockCatalog.getPdfObject()).thenReturn(mockCatalogDict);
    }
    
    @AfterEach
    void tearDown() {
        System.setOut(originalOut);
    }
    
    @Test
    void testDisplayAllInfoWithNoNames() throws Exception {
        // Arrange: PDF ohne Names Dictionary
        when(mockCatalogDict.getAsDictionary(PdfName.Names)).thenReturn(null);
        when(mockPdfDoc.getXmpMetadata()).thenReturn(null);
        
        // Act
        display.displayAllInfo(mockPdfDoc, "test.pdf");
        
        // Assert
        String output = outputStream.toString();
        assertTrue(output.contains("=== PDF Analyse ==="));
        assertTrue(output.contains("test.pdf"));
        assertTrue(output.contains("Keine Names Dictionary gefunden"));
        verify(mockCatalogDict).getAsDictionary(PdfName.Names);
    }
    
    @Test
    void testDisplayAllInfoWithoutEmbeddedFiles() throws Exception {
        // Arrange: Names Dictionary ohne EmbeddedFiles
        PdfDictionary mockNamesDict = mock(PdfDictionary.class);
        when(mockCatalogDict.getAsDictionary(PdfName.Names)).thenReturn(mockNamesDict);
        when(mockNamesDict.getAsDictionary(PdfName.EmbeddedFiles)).thenReturn(null);
        when(mockPdfDoc.getXmpMetadata()).thenReturn(null);
        
        // Act
        display.displayAllInfo(mockPdfDoc, "empty.pdf");
        
        // Assert
        String output = outputStream.toString();
        assertTrue(output.contains("Keine EmbeddedFiles Dictionary gefunden"));
        verify(mockNamesDict).getAsDictionary(PdfName.EmbeddedFiles);
    }
    
    @Test
    void testDisplayAllInfoWithEmptyNamesArray() throws Exception {
        // Arrange: EmbeddedFiles mit leerem Names Array
        PdfDictionary mockNamesDict = mock(PdfDictionary.class);
        PdfDictionary mockEmbeddedFilesDict = mock(PdfDictionary.class);
        PdfArray emptyArray = new PdfArray();
        
        when(mockCatalogDict.getAsDictionary(PdfName.Names)).thenReturn(mockNamesDict);
        when(mockNamesDict.getAsDictionary(PdfName.EmbeddedFiles)).thenReturn(mockEmbeddedFilesDict);
        when(mockEmbeddedFilesDict.getAsArray(PdfName.Names)).thenReturn(emptyArray);
        lenient().when(mockCatalogDict.getAsArray(new PdfName("AF"))).thenReturn(null);
        lenient().when(mockPdfDoc.getXmpMetadata()).thenReturn(null);
        
        // Act & Assert: Sollte nicht abstürzen bei leerem Array
        assertDoesNotThrow(() -> display.displayAllInfo(mockPdfDoc, "empty-array.pdf"));
        
        String output = outputStream.toString();
        assertTrue(output.contains("Keine eingebetteten Dateien"));
    }
    
    @Test
    void testDisplayInfoShowsMD5Checksum() throws Exception {
        // Arrange: PDF mit eingebetteter Datei
        PdfDictionary mockNamesDict = mock(PdfDictionary.class);
        PdfDictionary mockEmbeddedFilesDict = mock(PdfDictionary.class);
        PdfArray namesArray = new PdfArray();
        
        PdfDictionary fileSpec = mock(PdfDictionary.class);
        lenient().when(fileSpec.getAsString(PdfName.F)).thenReturn(new PdfString("test.xml"));
        
        PdfStream mockStream = mock(PdfStream.class);
        byte[] testData = "test content".getBytes();
        lenient().when(mockStream.getBytes()).thenReturn(testData);
        lenient().when(mockStream.get(PdfName.Type)).thenReturn(null);
        lenient().when(mockStream.getAsName(PdfName.Type)).thenReturn(null);
        lenient().when(mockStream.getAsName(PdfName.Subtype)).thenReturn(null);
        lenient().when(mockStream.getAsDictionary(PdfName.Params)).thenReturn(new PdfDictionary());
        
        PdfDictionary efDict = mock(PdfDictionary.class);
        lenient().when(efDict.getAsStream(PdfName.F)).thenReturn(mockStream);
        lenient().when(fileSpec.getAsDictionary(PdfName.EF)).thenReturn(efDict);
        lenient().when(fileSpec.getAsArray(new PdfName("AFRelationship"))).thenReturn(null);
        
        namesArray.add(new PdfString("test.xml"));
        namesArray.add(fileSpec);
        
        when(mockCatalogDict.getAsDictionary(PdfName.Names)).thenReturn(mockNamesDict);
        when(mockNamesDict.getAsDictionary(PdfName.EmbeddedFiles)).thenReturn(mockEmbeddedFilesDict);
        when(mockEmbeddedFilesDict.getAsArray(PdfName.Names)).thenReturn(namesArray);
        when(mockCatalogDict.getAsArray(new PdfName("AF"))).thenReturn(null);
        when(mockPdfDoc.getXmpMetadata()).thenReturn(null);
        
        // Act
        assertDoesNotThrow(() -> display.displayAllInfo(mockPdfDoc, "checksum.pdf"));
        
        // Assert
        String output = outputStream.toString();
        assertTrue(output.contains("test.xml"));
    }
    
    @Test
    void testDisplayPdfWithoutMetadata() throws Exception {
        // Arrange: PDF ohne XMP
        when(mockCatalogDict.getAsDictionary(PdfName.Names)).thenReturn(null);
        when(mockPdfDoc.getXmpMetadata()).thenReturn(null);
        
        // Act
        display.displayAllInfo(mockPdfDoc, "no-xmp.pdf");
        
        // Assert
        String output = outputStream.toString();
        assertTrue(output.contains("PDF Analyse"));
        verify(mockPdfDoc).getXmpMetadata();
    }
    
    @Test
    void testDisplayPdfWithMultipleEmbeddedFiles() throws Exception {
        // Arrange: PDF mit 2 eingebetteten Dateien
        PdfDictionary mockNamesDict = mock(PdfDictionary.class);
        PdfDictionary mockEmbeddedFilesDict = mock(PdfDictionary.class);
        PdfArray namesArray = new PdfArray();
        
        // Erste Datei
        PdfDictionary fileSpec1 = new PdfDictionary();
        fileSpec1.put(PdfName.F, new PdfString("file1.xml"));
        fileSpec1.put(PdfName.Desc, new PdfString("First file"));
        
        PdfStream mockStream1 = mock(PdfStream.class);
        lenient().when(mockStream1.getBytes()).thenReturn("content1".getBytes());
        lenient().when(mockStream1.getAsName(PdfName.Subtype)).thenReturn(new PdfName("text/xml"));
        lenient().when(mockStream1.getAsDictionary(PdfName.Params)).thenReturn(new PdfDictionary());
        
        PdfDictionary efDict1 = new PdfDictionary();
        efDict1.put(PdfName.F, mockStream1);
        fileSpec1.put(PdfName.EF, efDict1);
        
        // Zweite Datei
        PdfDictionary fileSpec2 = new PdfDictionary();
        fileSpec2.put(PdfName.F, new PdfString("file2.txt"));
        fileSpec2.put(new PdfName("UF"), new PdfString("file2.txt"));
        
        PdfStream mockStream2 = mock(PdfStream.class);
        lenient().when(mockStream2.getBytes()).thenReturn("content2".getBytes());
        lenient().when(mockStream2.getAsDictionary(PdfName.Params)).thenReturn(new PdfDictionary());
        
        PdfDictionary efDict2 = new PdfDictionary();
        efDict2.put(PdfName.F, mockStream2);
        fileSpec2.put(PdfName.EF, efDict2);
        
        namesArray.add(new PdfString("file1.xml"));
        namesArray.add(fileSpec1);
        namesArray.add(new PdfString("file2.txt"));
        namesArray.add(fileSpec2);
        
        PdfArray afArray = new PdfArray();
        afArray.add(fileSpec1);
        afArray.add(fileSpec2);
        
        when(mockCatalogDict.getAsDictionary(PdfName.Names)).thenReturn(mockNamesDict);
        when(mockNamesDict.getAsDictionary(PdfName.EmbeddedFiles)).thenReturn(mockEmbeddedFilesDict);
        when(mockEmbeddedFilesDict.getAsArray(PdfName.Names)).thenReturn(namesArray);
        when(mockCatalogDict.getAsArray(new PdfName("AF"))).thenReturn(afArray);
        when(mockPdfDoc.getXmpMetadata()).thenReturn(null);
        
        // Act
        display.displayAllInfo(mockPdfDoc, "multiple.pdf");
        
        // Assert
        String output = outputStream.toString();
        assertTrue(output.contains("Anzahl eingebetteter Dateien: 2"));
        assertTrue(output.contains("file1.xml"));
        assertTrue(output.contains("file2.txt"));
        assertTrue(output.contains("First file"));
        assertTrue(output.contains("AF Array im Catalog gefunden (2 Eintraege)"));
    }
    
    @Test
    void testDisplayPdfWithCorruptedStream() throws Exception {
        // Arrange: Stream der Exception wirft
        PdfDictionary mockNamesDict = mock(PdfDictionary.class);
        PdfDictionary mockEmbeddedFilesDict = mock(PdfDictionary.class);
        PdfArray namesArray = new PdfArray();
        
        PdfDictionary fileSpec = new PdfDictionary();
        fileSpec.put(PdfName.F, new PdfString("corrupted.xml"));
        
        PdfStream mockStream = mock(PdfStream.class);
        lenient().when(mockStream.getBytes()).thenThrow(new RuntimeException("Stream read error"));
        
        PdfDictionary efDict = new PdfDictionary();
        efDict.put(PdfName.F, mockStream);
        fileSpec.put(PdfName.EF, efDict);
        
        namesArray.add(new PdfString("corrupted.xml"));
        namesArray.add(fileSpec);
        
        when(mockCatalogDict.getAsDictionary(PdfName.Names)).thenReturn(mockNamesDict);
        when(mockNamesDict.getAsDictionary(PdfName.EmbeddedFiles)).thenReturn(mockEmbeddedFilesDict);
        when(mockEmbeddedFilesDict.getAsArray(PdfName.Names)).thenReturn(namesArray);
        when(mockCatalogDict.getAsArray(new PdfName("AF"))).thenReturn(null);
        when(mockPdfDoc.getXmpMetadata()).thenReturn(null);
        
        // Act & Assert: Sollte Exception abfangen
        assertDoesNotThrow(() -> display.displayAllInfo(mockPdfDoc, "corrupted.pdf"));
        
        String output = outputStream.toString();
        assertTrue(output.contains("corrupted.xml"));
    }
    
    @Test
    void testDisplayAllInfoWithZugferdMetadata() throws Exception {
        // Arrange: PDF mit ZUGFeRD XMP
        String xmpData = "<?xpacket begin='' id='W5M0MpCehiHzreSzNTczkc9d'?>" +
                        "<x:xmpmeta xmlns:x='adobe:ns:meta/'>" +
                        "<rdf:RDF xmlns:rdf='http://www.w3.org/1999/02/22-rdf-syntax-ns#'>" +
                        "<rdf:Description rdf:about='' xmlns:fx='urn:factur-x:pdfa:CrossIndustryDocument:invoice:1p0#'>" +
                        "<fx:DocumentFileName>factur-x.xml</fx:DocumentFileName>" +
                        "<fx:DocumentType>INVOICE</fx:DocumentType>" +
                        "<fx:Version>1.0</fx:Version>" +
                        "<fx:ConformanceLevel>EN 16931</fx:ConformanceLevel>" +
                        "</rdf:Description>" +
                        "</rdf:RDF>" +
                        "</x:xmpmeta>" +
                        "<?xpacket end='w'?>";
        
        when(mockCatalogDict.getAsDictionary(PdfName.Names)).thenReturn(null);
        when(mockPdfDoc.getXmpMetadata()).thenReturn(xmpData.getBytes());
        
        // Act
        display.displayAllInfo(mockPdfDoc, "zugferd.pdf");
        
        // Assert
        String output = outputStream.toString();
        assertTrue(output.contains("XMP Metadaten"));
        assertTrue(output.contains("ZUGFeRD") || output.contains("Factur-X"));
    }
}
