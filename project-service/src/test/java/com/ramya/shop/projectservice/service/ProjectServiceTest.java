
package com.ramya.shop.projectservice.service;

import com.ramya.shop.projectservice.dto.ApiResponse;
import com.ramya.shop.projectservice.dto.ProjectRequest;
import com.ramya.shop.projectservice.dto.ProjectResponse;
import com.ramya.shop.projectservice.dto.ProjectStatusRequest;
import com.ramya.shop.projectservice.entity.Project;
import com.ramya.shop.projectservice.entity.ProjectStatus;
import com.ramya.shop.projectservice.exception.DuplicateProjectException;
import com.ramya.shop.projectservice.exception.ProjectHasResourcesException;
import com.ramya.shop.projectservice.exception.ProjectNotFoundException;
import com.ramya.shop.projectservice.repository.ProjectRepository;
import com.ramya.shop.projectservice.repository.TestSuiteRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.Optional;

import static org.hibernate.validator.internal.util.Contracts.assertNotNull;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ProjectServiceTest {

    private ProjectRepository projectRepository;
    private TestSuiteRepository testSuiteRepository;

    private ProjectService projectService;

    @BeforeEach
    void setUp() {

        projectRepository = mock(ProjectRepository.class);
        testSuiteRepository = mock(TestSuiteRepository.class);

        projectService = new ProjectService(
                projectRepository,
                testSuiteRepository
        );
    }


    @Test
    void createProject_shouldReturnProject_whenNameIsUnique() {

        // Arrange: Prepare the input
        ProjectRequest request = new ProjectRequest();
        request.setName("Automation Platform");
        request.setDescription("Platform for managing test executions");

        // Arrange: Tell Mockito that the project doesn't exist
        when(projectRepository.existsByNormalizedName("automation platform"))
                .thenReturn(false);

        // Arrange: Simulate saving the project
        Project savedProject = new Project();
        savedProject.setId(1L);
        savedProject.setName("Automation Platform");
        savedProject.setDescription("Platform for managing test executions");

        when(projectRepository.saveAndFlush(any(Project.class)))
                .thenReturn(savedProject);

        // Act: Call the actual service method
        ApiResponse<ProjectResponse> response =
                projectService.createProject(request);

        // Assert: Verify the response
        assertEquals(201, response.getStatus());

        assertEquals("Project Created Successfully", response.getMessage());

        assertNotNull(response.getData());

        assertEquals(1L, response.getData().getId());

        assertEquals("Automation Platform", response.getData().getName());

        assertEquals(
                "Platform for managing test executions",
                response.getData().getDescription()
        );

        // Verify: Ensure repository methods were called
        verify(projectRepository).existsByNormalizedName("automation platform");

        verify(projectRepository).saveAndFlush(any(Project.class));

    }


    @Test
    void createProject_shouldThrowException_whenProjectAlreadyExists() {

        // Arrange: Prepare the request
        ProjectRequest request = new ProjectRequest();
        request.setName("Automation Platform");
        request.setDescription("Duplicate project test");

        // Tell Mockito that the project already exists
        when(projectRepository.existsByNormalizedName("automation platform"))
                .thenReturn(true);

        // Act + Assert: Expect DuplicateProjectException
        DuplicateProjectException exception = assertThrows(
                DuplicateProjectException.class,
                () -> projectService.createProject(request)
        );

        // Verify the exception message
        assertEquals(
                "Project already exists with name: Automation Platform",
                exception.getMessage()
        );

        // Verify that the save operation was never executed
        verify(projectRepository, never()).saveAndFlush(any(Project.class));
    }


    @Test
    void createProject_shouldThrowDuplicateException_whenDatabaseRejectsSave() {

        // Arrange
        ProjectRequest request = new ProjectRequest();
        request.setName("Automation Platform");
        request.setDescription("Testing database exception");

        when(projectRepository.existsByNormalizedName("automation platform"))
                .thenReturn(false);

        when(projectRepository.saveAndFlush(any(Project.class)))
                .thenThrow(new DataIntegrityViolationException("Database constraint violation"));

        // Act + Assert
        DuplicateProjectException exception = assertThrows(
                DuplicateProjectException.class,
                () -> projectService.createProject(request)
        );

        assertEquals(
                "Project already exists with name: Automation Platform",
                exception.getMessage()
        );

        // Verify save was attempted
        verify(projectRepository).saveAndFlush(any(Project.class));
    }


    @Test
    void getProjectById_shouldReturnProject_whenProjectExists() {

        // Arrange
        Long projectId = 1L;

        Project existingProject = new Project();
        existingProject.setId(projectId);
        existingProject.setName("Automation Platform");
        existingProject.setDescription("Test execution platform");
        existingProject.setStatus(ProjectStatus.ACTIVE);

        when(projectRepository.findById(projectId))
                .thenReturn(Optional.of(existingProject));

        // Act
        ApiResponse<ProjectResponse> response =
                projectService.getProjectById(projectId);

        // Assert
        assertEquals(200, response.getStatus());
        assertEquals("Project Found with Id :1", response.getMessage());

        assertNotNull(response.getData());
        assertEquals(projectId, response.getData().getId());
        assertEquals("Automation Platform", response.getData().getName());
        assertEquals(ProjectStatus.ACTIVE, response.getData().getStatus());

        verify(projectRepository).findById(projectId);
    }



    @Test
    void getProjectById_shouldThrowException_whenProjectDoesNotExist() {

        // Arrange
        Long projectId = 100L;

        when(projectRepository.findById(projectId))
                .thenReturn(Optional.empty());

        // Act + Assert
        ProjectNotFoundException exception = assertThrows(
                ProjectNotFoundException.class,
                () -> projectService.getProjectById(projectId)
        );

        // Verify exception message
        assertEquals(
                "Project not found with ID: 100",
                exception.getMessage()
        );

        // Verify repository interaction
        verify(projectRepository).findById(projectId);
    }


    @Test
    void updateProject_shouldReturnUpdatedProject_whenProjectExists() {

        // Arrange
        Long projectId = 1L;

        Project existingProject = new Project();
        existingProject.setId(projectId);
        existingProject.setName("Automation Platform");
        existingProject.setDescription("Old description");
        existingProject.setStatus(ProjectStatus.ACTIVE);

        ProjectRequest request = new ProjectRequest();
        request.setName("Automation Platform");
        request.setDescription("Updated test execution platform");

        when(projectRepository.findById(projectId))
                .thenReturn(Optional.of(existingProject));

        when(projectRepository.existsByNormalizedNameAndIdNot(
                "automation platform", projectId))
                .thenReturn(false);

        when(projectRepository.saveAndFlush(any(Project.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        ApiResponse<ProjectResponse> response =
                projectService.updateProject(projectId, request);

        // Assert
        assertEquals(200, response.getStatus());
        assertEquals("Project Updated Successfully", response.getMessage());

        assertEquals("Automation Platform", response.getData().getName());
        assertEquals(
                "Updated test execution platform",
                response.getData().getDescription()
        );

        verify(projectRepository).findById(projectId);
        verify(projectRepository).saveAndFlush(any(Project.class));
    }


    @Test
    void updateProject_shouldThrowException_whenNameAlreadyExists() {

        // Arrange
        Long projectId = 1L;

        Project existingProject = new Project();
        existingProject.setId(projectId);
        existingProject.setName("Automation Platform");

        ProjectRequest request = new ProjectRequest();
        request.setName("Execution Manager");
        request.setDescription("Updated description");

        when(projectRepository.findById(projectId))
                .thenReturn(Optional.of(existingProject));

        when(projectRepository.existsByNormalizedNameAndIdNot(
                "execution manager", projectId))
                .thenReturn(true);

        // Act + Assert
        DuplicateProjectException exception = assertThrows(
                DuplicateProjectException.class,
                () -> projectService.updateProject(projectId, request)
        );

        assertEquals(
                "Project already exists with name: Execution Manager",
                exception.getMessage()
        );

        // Verify saving never happened
        verify(projectRepository, never())
                .saveAndFlush(any(Project.class));
    }


    @Test
    void updateProject_shouldThrowException_whenProjectDoesNotExist() {

        // Arrange
        Long projectId = 100L;

        ProjectRequest request = new ProjectRequest();
        request.setName("New Project");
        request.setDescription("New description");

        when(projectRepository.findById(projectId))
                .thenReturn(Optional.empty());

        // Act + Assert
        ProjectNotFoundException exception = assertThrows(
                ProjectNotFoundException.class,
                () -> projectService.updateProject(projectId, request)
        );

        assertEquals(
                "Project not found with ID: 100",
                exception.getMessage()
        );

        // Verify these operations never happen
        verify(projectRepository, never())
                .existsByNormalizedNameAndIdNot(anyString(), anyLong());

        verify(projectRepository, never())
                .saveAndFlush(any(Project.class));
    }


    @Test
    void deleteProject_shouldThrowException_whenProjectContainsTestSuites() {

        // Arrange
        Long projectId = 1L;

        Project existingProject = new Project();
        existingProject.setId(projectId);
        existingProject.setName("Automation Platform");

        when(projectRepository.findById(projectId))
                .thenReturn(Optional.of(existingProject));

        when(testSuiteRepository.existsByProjectId(projectId))
                .thenReturn(true);

        // Act + Assert
        ProjectHasResourcesException exception = assertThrows(
                ProjectHasResourcesException.class,
                () -> projectService.deleteProject(projectId)
        );

        assertEquals(
                "Cannot delete Project because it contains Test Suites",
                exception.getMessage()
        );

        // Verify project deletion never happened
        verify(projectRepository, never()).delete(any(Project.class));
    }


    @Test
    void deleteProject_shouldDeleteProject_whenNoTestSuitesExist() {

        // Arrange
        Long projectId = 1L;

        Project existingProject = new Project();
        existingProject.setId(projectId);
        existingProject.setName("Automation Platform");

        when(projectRepository.findById(projectId))
                .thenReturn(Optional.of(existingProject));

        when(testSuiteRepository.existsByProjectId(projectId))
                .thenReturn(false);

        // Act
        ApiResponse<Void> response = projectService.deleteProject(projectId);

        // Assert
        assertEquals(200, response.getStatus());

        assertEquals(
                "Project deleted with Id : 1",
                response.getMessage()
        );

        assertNull(response.getData());

        // Verify deletion happened
        verify(projectRepository).delete(existingProject);
    }


    @Test
    void deleteProject_shouldThrowException_whenProjectDoesNotExist() {

        // Arrange
        Long projectId = 100L;

        when(projectRepository.findById(projectId))
                .thenReturn(Optional.empty());

        // Act + Assert
        ProjectNotFoundException exception = assertThrows(
                ProjectNotFoundException.class,
                () -> projectService.deleteProject(projectId)
        );

        assertEquals(
                "Project not found with ID: 100",
                exception.getMessage()
        );

        // Verify no further operations happen
        verify(testSuiteRepository, never()).existsByProjectId(projectId);

        verify(projectRepository, never()).delete(any(Project.class));
    }


    @Test
    void updateProjectStatus_shouldUpdateStatus_whenProjectExists() {

        // Arrange
        Long projectId = 1L;

        Project existingProject = new Project();
        existingProject.setId(projectId);
        existingProject.setName("Automation Platform");
        existingProject.setStatus(ProjectStatus.ACTIVE);

        ProjectStatusRequest request = new ProjectStatusRequest();
        request.setStatus(ProjectStatus.ARCHIVED);

        when(projectRepository.findById(projectId))
                .thenReturn(Optional.of(existingProject));

        when(projectRepository.save(any(Project.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        ApiResponse<ProjectResponse> response =
                projectService.updateProjectStatus(projectId, request);

        // Assert
        assertEquals(200, response.getStatus());

        assertEquals(
                "Project Status updated Successfully .",
                response.getMessage()
        );

        assertEquals(
                ProjectStatus.ARCHIVED,
                response.getData().getStatus()
        );

        // Verify repository interactions
        verify(projectRepository).findById(projectId);
        verify(projectRepository).save(any(Project.class));
    }


}
