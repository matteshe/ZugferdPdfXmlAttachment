import com.itextpdf.kernel.pdf.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Unit Tests für PdfEmbedder mit Mockito.
 * Diese Tests verwenden Mocks um die Geschäftslogik isoliert zu testen.
 * Für umfassende Integration Tests mit echten PDFs siehe PdfEmbedderIT.java
 */
@ExtendWith(MockitoExtension.class)
class PdfEmbedderTest {
    
    private PdfEmbedder embedder;
    
    @Mock
    private PdfDocument mockPdfDoc;
    
    @Mock
    private PdfCatalog mockCatalog;
    
    @Mock
    private PdfDictionary mockCatalogDict;
    
    @BeforeEach
    void setUp() {
        embedder = new PdfEmbedder();
        
        // Standard-Mock-Verhalten
        when(mockPdfDoc.getCatalog()).thenReturn(mockCatalog);
        when(mockCatalog.getPdfObject()).thenReturn(mockCatalogDict);
    }
    
    @Test
    void testUpdateMetadataOnlyWithNoNames() throws Exception {
        // Arrange: PDF ohne Names Dictionary
        when(mockCatalogDict.getAsDictionary(PdfName.Names)).thenReturn(null);
        
        // Act: Sollte keine Exception werfen
        assertDoesNotThrow(() -> embedder.updateMetadataOnly(mockPdfDoc));
        
        // Assert: Verify dass Catalog abgefragt wurde
        verify(mockCatalog, atLeastOnce()).getPdfObject();
        verify(mockCatalogDict).getAsDictionary(PdfName.Names);
    }
    
    @Test
    void testUpdateMetadataOnlyWithNoEmbeddedFiles() throws Exception {
        // Arrange: Names Dictionary ohne EmbeddedFiles
        PdfDictionary mockNamesDict = mock(PdfDictionary.class);
        when(mockCatalogDict.getAsDictionary(PdfName.Names)).thenReturn(mockNamesDict);
        when(mockNamesDict.getAsDictionary(PdfName.EmbeddedFiles)).thenReturn(null);
        
        // Act
        assertDoesNotThrow(() -> embedder.updateMetadataOnly(mockPdfDoc));
        
        // Assert
        verify(mockNamesDict).getAsDictionary(PdfName.EmbeddedFiles);
    }
    
    @Test
    void testUpdateMetadataOnlyWithEmptyNamesArray() throws Exception {
        // Arrange: EmbeddedFiles mit leerem Names Array
        PdfDictionary mockNamesDict = mock(PdfDictionary.class);
        PdfDictionary mockEmbeddedFilesDict = mock(PdfDictionary.class);
        PdfArray emptyArray = new PdfArray();
        
        when(mockCatalogDict.getAsDictionary(PdfName.Names)).thenReturn(mockNamesDict);
        when(mockNamesDict.getAsDictionary(PdfName.EmbeddedFiles)).thenReturn(mockEmbeddedFilesDict);
        when(mockEmbeddedFilesDict.getAsArray(PdfName.Names)).thenReturn(emptyArray);
        
        // Act: Sollte nicht abstürzen bei leerem Array
        assertDoesNotThrow(() -> embedder.updateMetadataOnly(mockPdfDoc));
        
        // Assert
        verify(mockEmbeddedFilesDict).getAsArray(PdfName.Names);
    }
}
