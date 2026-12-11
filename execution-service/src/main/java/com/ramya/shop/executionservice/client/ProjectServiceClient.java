package com.ramya.shop.executionservice.client;

import com.ramya.shop.executionservice.dto.ProjectServiceApiResponse;
import com.ramya.shop.executionservice.dto.TestCaseSnapshotResponse;
import com.ramya.shop.executionservice.dto.TestSuiteSnapshotResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.List;

@FeignClient(name = "project-service", url = "${project-service.url}")
public interface ProjectServiceClient {

    @GetMapping("/api/test-cases/project/{projectId}")
    ProjectServiceApiResponse<List<TestCaseSnapshotResponse>> getAllTestCasesByProjectId(@PathVariable("projectId") Long projectId);

    @GetMapping("/api/test-suites/{suiteId}")
    ProjectServiceApiResponse<TestSuiteSnapshotResponse> getTestSuiteById(@PathVariable("suiteId") Long suiteId);

}