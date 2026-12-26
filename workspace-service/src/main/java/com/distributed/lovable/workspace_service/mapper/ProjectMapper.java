package com.distributed.lovable.workspace_service.mapper;

import com.distributed.lovable.workspace_service.dto.project.ProjectResponse;
import com.distributed.lovable.workspace_service.dto.project.ProjectSummeryResponse;
import com.distributed.lovable.workspace_service.entity.Project;
import com.distributed_lovable.common_lib.enums.ProjectRole;
import org.mapstruct.Mapper;

import java.util.List;

@Mapper(componentModel = "spring")
public interface ProjectMapper {
    ProjectResponse toProjectResponse(Project project);

    List<ProjectSummeryResponse> toListOfProjects(List<Project> projects);

    ProjectSummeryResponse toProjectSummeryResponse(Project project, ProjectRole role);


}
