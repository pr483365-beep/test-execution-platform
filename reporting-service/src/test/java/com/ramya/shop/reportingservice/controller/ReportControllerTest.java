package com.ramya.shop.reportingservice.controller;

import com.ramya.shop.reportingservice.dto.ReportDownloadMetadata;
import com.ramya.shop.reportingservice.exception.*;
import com.ramya.shop.reportingservice.handler.GlobalExceptionHandler;
import com.ramya.shop.reportingservice.service.ReportDownloadService;
import com.ramya.shop.reportingservice.service.ReportService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.io.OutputStream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import static org.springframework.test.web.servlet.request
        .MockMvcRequestBuilders.*;

import static org.springframework.test.web.servlet.result
        .MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class ReportControllerTest {

    @Mock
    private ReportService reportService;

    @Mock
    private ReportDownloadService reportDownloadService;

    @InjectMocks
    private ReportController reportController;

    private MockMvc mockMvc;

    private static final Long REPORT_ID = 101L;

    private static final String DOWNLOAD_URL =
            "/api/reports/101/download";

    private static final String FILE_NAME =
            "Regression_Execution_v1.pdf";

    private static final byte[] PDF_BYTES =
            {37, 80, 68, 70, 45, 49, 46, 52};

    @BeforeEach
    void setUp() {

        mockMvc = MockMvcBuilders
                .standaloneSetup(reportController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    private ReportDownloadMetadata createMetadata() {

        return new ReportDownloadMetadata(
                REPORT_ID,
                FILE_NAME,
                "executions/201/detailed/report-v1/test.pdf",
                (long) PDF_BYTES.length
        );
    }

    @Test
    void shouldDownloadReportSuccessfully() throws Exception {

        ReportDownloadMetadata metadata = createMetadata();

        when(reportDownloadService.getDownloadMetadata(REPORT_ID))
                .thenReturn(metadata);

        doAnswer(invocation -> {

            OutputStream outputStream =
                    invocation.getArgument(1);

            outputStream.write(PDF_BYTES);

            return null;

        }).when(reportDownloadService).streamReport(
                eq(metadata),
                any(OutputStream.class)
        );

        MvcResult result = mockMvc.perform(get(DOWNLOAD_URL))
                .andExpect(request().asyncStarted())
                .andReturn();

        MvcResult completedResult = mockMvc
                .perform(asyncDispatch(result))

                .andExpect(status().isOk())

                .andExpect(content().contentType(
                        MediaType.APPLICATION_PDF
                ))

                .andExpect(header().string(
                        HttpHeaders.CONTENT_LENGTH,
                        String.valueOf(PDF_BYTES.length)
                ))

                .andExpect(header().string(
                        HttpHeaders.CACHE_CONTROL,
                        "no-store"
                ))

                .andExpect(header().string(
                        "X-Content-Type-Options",
                        "nosniff"
                ))

                .andExpect(content().bytes(PDF_BYTES))

                .andReturn();

        String dispositionHeader =
                completedResult.getResponse()
                        .getHeader(HttpHeaders.CONTENT_DISPOSITION);

        assertNotNull(dispositionHeader);

        ContentDisposition disposition =
                ContentDisposition.parse(dispositionHeader);

        assertEquals("attachment", disposition.getType());

        assertEquals(FILE_NAME, disposition.getFilename());

        verify(reportDownloadService)
                .getDownloadMetadata(REPORT_ID);

        verify(reportDownloadService).streamReport(
                eq(metadata),
                any(OutputStream.class)
        );
    }

    @Test
    void shouldReturn404WhenReportDoesNotExist()
            throws Exception {

        when(reportDownloadService.getDownloadMetadata(REPORT_ID))
                .thenThrow(new ReportNotFoundException(
                        "Report not found with ID: 101"
                ));

        mockMvc.perform(get(DOWNLOAD_URL))

                .andExpect(status().isNotFound())

                .andExpect(request().asyncNotStarted())

                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_JSON
                ))

                .andExpect(jsonPath("$.message").value(
                        "Report not found with ID: 101"
                ));

        verify(reportDownloadService, never()).streamReport(
                any(), any()
        );
    }

    @Test
    void shouldReturn409WhenReportIsNotReady()
            throws Exception {

        when(reportDownloadService.getDownloadMetadata(REPORT_ID))
                .thenThrow(new ReportNotReadyException(
                        "Report is not available for download"
                ));

        mockMvc.perform(get(DOWNLOAD_URL))

                .andExpect(status().isConflict())

                .andExpect(request().asyncNotStarted())

                .andExpect(jsonPath("$.message").value(
                        "Report is not available for download"
                ));

        verify(reportDownloadService, never()).streamReport(
                any(), any()
        );
    }

    @Test
    void shouldReturn500ForInvalidReportMetadata()
            throws Exception {

        when(reportDownloadService.getDownloadMetadata(REPORT_ID))
                .thenThrow(new ReportStorageException(
                        "Invalid report metadata"
                ));

        mockMvc.perform(get(DOWNLOAD_URL))

                .andExpect(status().isInternalServerError())

                .andExpect(request().asyncNotStarted())

                .andExpect(jsonPath("$.message").value(
                        "Unable to process report storage operation"
                ));

        verify(reportDownloadService, never()).streamReport(
                any(), any()
        );
    }

    @Test
    void shouldReturn503WhenStorageIsTemporarilyUnavailable()
            throws Exception {

        ReportDownloadMetadata metadata = createMetadata();

        when(reportDownloadService.getDownloadMetadata(REPORT_ID))
                .thenReturn(metadata);

        doThrow(new ServiceUnavailableException(
                "Report storage is temporarily unavailable",
                new java.net.ConnectException("Connection refused")
        )).when(reportDownloadService).streamReport(
                eq(metadata),
                any(OutputStream.class)
        );

        MvcResult result = mockMvc.perform(get(DOWNLOAD_URL))

                .andExpect(request().asyncStarted())

                .andReturn();

        mockMvc.perform(asyncDispatch(result))

                .andExpect(status().isServiceUnavailable())

                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_JSON
                ))

                .andExpect(header().doesNotExist(
                        HttpHeaders.CONTENT_DISPOSITION
                ))

                .andExpect(jsonPath("$.message").value(
                        "A dependent service is temporarily unavailable"
                ));
    }

    @Test
    void shouldReturn500WhenStoredPdfIsMissing()
            throws Exception {

        ReportDownloadMetadata metadata = createMetadata();

        when(reportDownloadService.getDownloadMetadata(REPORT_ID))
                .thenReturn(metadata);

        doThrow(new ReportStorageException(
                "Unable to open report stream from storage"
        )).when(reportDownloadService).streamReport(
                eq(metadata),
                any(OutputStream.class)
        );

        MvcResult result = mockMvc.perform(get(DOWNLOAD_URL))

                .andExpect(request().asyncStarted())

                .andReturn();

        mockMvc.perform(asyncDispatch(result))

                .andExpect(status().isInternalServerError())

                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_JSON
                ))

                .andExpect(header().doesNotExist(
                        HttpHeaders.CONTENT_DISPOSITION
                ));
    }

    @Test
    void shouldReturn400ForInvalidReportId()
            throws Exception {

        mockMvc.perform(
                        get("/api/reports/invalid/download")
                )

                .andExpect(status().isBadRequest())

                .andExpect(request().asyncNotStarted());

        verifyNoInteractions(reportDownloadService);
    }
}