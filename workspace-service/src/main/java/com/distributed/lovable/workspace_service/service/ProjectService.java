package com.distributed.lovable.workspace_service.service;

import com.distributed.lovable.workspace_service.dto.project.ProjectRequest;
import com.distributed.lovable.workspace_service.dto.project.ProjectResponse;
import com.distributed.lovable.workspace_service.dto.project.ProjectSummeryResponse;
import com.distributed_lovable.common_lib.enums.ProjectPermission;

import java.util.List;

public interface ProjectService {
    List<ProjectSummeryResponse> getUserProjects();

    ProjectSummeryResponse getUserProjectById(Long id);

    ProjectResponse createProject(ProjectRequest request);

    ProjectResponse updateProject(Long id, ProjectRequest request);

    Void softDelete(Long id);

    boolean hasPermission(Long projectId, ProjectPermission permission);
}



