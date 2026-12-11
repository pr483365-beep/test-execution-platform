package com.ramya.shop.reportingservice.config;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.web.servlet.config.annotation.AsyncSupportConfigurer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class ReportWebMvcConfig implements WebMvcConfigurer {

    private final ThreadPoolTaskExecutor reportDownloadExecutor;

    private final ReportDownloadProperties downloadProperties;

    public ReportWebMvcConfig(
            @Qualifier("reportDownloadExecutor")
            ThreadPoolTaskExecutor reportDownloadExecutor,
            ReportDownloadProperties downloadProperties
    ) {

        this.reportDownloadExecutor = reportDownloadExecutor;

        this.downloadProperties = downloadProperties;
    }

    @Override
    public void configureAsyncSupport(
            AsyncSupportConfigurer configurer
    ) {

        configurer.setTaskExecutor(reportDownloadExecutor);

        configurer.setDefaultTimeout(
                downloadProperties.getTimeoutMs()
        );
    }
}