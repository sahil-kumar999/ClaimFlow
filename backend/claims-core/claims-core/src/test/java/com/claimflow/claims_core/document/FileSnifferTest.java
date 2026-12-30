
package com.claimflow.claims_core.document;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertFalse;

import org.junit.jupiter.api.Test;

class FileSnifferTest {

    @Test
    void shouldDetectPdfFile() {
        byte[] data = {'%', 'P', 'D', 'F', '-', '1', '.', '7'};

        assertEquals("application/pdf", FileSniffer.detect(data));
    }

    @Test
    void shouldDetectJpegFile() {
        byte[] data = {
                (byte) 0xFF,
                (byte) 0xD8,
                (byte) 0xFF,
                (byte) 0xE0
        };

        assertEquals("image/jpeg", FileSniffer.detect(data));
    }

    @Test
    void shouldDetectPngFile() {
        byte[] data = {
                (byte) 0x89,
                0x50,
                0x4E,
                0x47,
                0x0D,
                0x0A,
                0x1A,
                0x0A
        };

        assertEquals("image/png", FileSniffer.detect(data));
    }

    @Test
    void shouldDetectWebpFile() {
        byte[] data = {
                'R', 'I', 'F', 'F',
                0, 0, 0, 0,
                'W', 'E', 'B', 'P'
        };

        assertEquals("image/webp", FileSniffer.detect(data));
    }

    @Test
    void shouldRejectUnsupportedFile() {
        byte[] data = "This is a text file".getBytes();

        assertNull(FileSniffer.detect(data));
    }

    @Test
    void shouldRejectNullFile() {
        assertNull(FileSniffer.detect(null));
    }

    @Test
    void shouldIdentifyImageTypes() {
        assertTrue(FileSniffer.isImage("image/jpeg"));
        assertTrue(FileSniffer.isImage("image/png"));
        assertTrue(FileSniffer.isImage("image/webp"));
        assertFalse(FileSniffer.isImage("application/pdf"));
        assertFalse(FileSniffer.isImage(null));
    }
}
