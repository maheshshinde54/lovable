package com.distributed.lovable.workspace_service.service.impl;

import com.distributed.lovable.workspace_service.client.AccountClient;
import com.distributed.lovable.workspace_service.dto.project.ProjectRequest;
import com.distributed.lovable.workspace_service.dto.project.ProjectResponse;
import com.distributed.lovable.workspace_service.dto.project.ProjectSummeryResponse;
import com.distributed.lovable.workspace_service.entity.Project;
import com.distributed.lovable.workspace_service.entity.ProjectMember;
import com.distributed.lovable.workspace_service.entity.ProjectMemberId;
import com.distributed.lovable.workspace_service.mapper.ProjectMapper;
import com.distributed.lovable.workspace_service.repository.ProjectMemberRepository;
import com.distributed.lovable.workspace_service.repository.ProjectRepository;
import com.distributed.lovable.workspace_service.security.SecurityExpressions;
import com.distributed.lovable.workspace_service.service.ProjectService;
import com.distributed.lovable.workspace_service.service.ProjectTemplateService;
import com.distributed_lovable.common_lib.dto.PlanDto;
import com.distributed_lovable.common_lib.enums.ProjectPermission;
import com.distributed_lovable.common_lib.enums.ProjectRole;
import com.distributed_lovable.common_lib.error.BadRequestException;
import com.distributed_lovable.common_lib.error.ResourceNotFoundException;
import com.distributed_lovable.common_lib.security.AuthUtil;
import jakarta.transaction.Transactional;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@Transactional
public class ProjectServiceImpl implements ProjectService {
    ProjectRepository projectRepository;
    ProjectMapper projectMapper;
    ProjectMemberRepository projectMemberRepository;
    AuthUtil authUtil;
    ProjectTemplateService projectTemplateService;
    AccountClient accountClient;
    SecurityExpressions securityExpression;


    @Override
    public List<ProjectSummeryResponse> getUserProjects() {
        Long userId = authUtil.getCurrentUserId();
        log.info("ProjectServiceImpl.getUserProjects called for userId={}", userId);
        var projectWithRoles = projectRepository.findAllAccessibleProjectsByUser(userId);
        log.debug("Found {} accessible projects for userId={}", projectWithRoles.size(), userId);
        return projectWithRoles.stream()
                               .map(p -> projectMapper.toProjectSummeryResponse(p.getProject(), p.getRole()))
                               .toList();
    }

    @Override
    @PreAuthorize("@security.canViewProject(#projectId)")
    public ProjectSummeryResponse getUserProjectById(Long projectId) {
        Long userId = authUtil.getCurrentUserId();
        log.info("ProjectServiceImpl.getUserProjectById called for projectId={} userId={}", projectId, userId);
        ProjectRepository.ProjectWithRole projectWithRole = projectRepository.findAllAccessibleProjectsByIdWithRole(projectId, userId)
                                                                             .orElseThrow(() -> new ResourceNotFoundException("ProjectId ", projectId.toString()));
        return projectMapper.toProjectSummeryResponse(projectWithRole.getProject(), projectWithRole.getRole());
    }

    @Override
    public ProjectResponse createProject(ProjectRequest request) {
        Long ownerUserId = authUtil.getCurrentUserId();
//        log.info("ProjectServiceImpl.createProject called for userId={}", userId);
//        log.debug("ProjectRequest payload: {}", request);

//        User owner = userRepository.findById(userId)
//                                   .orElseThrow(() -> new ResourceNotFoundException("User", userId.toString()));
        //       UserDto owner = accountClient.getReferenceById(userId);

        if (!canCreateNewProject()) {
            throw new BadRequestException("User can not create a new project with current plan. Please upgrade plan");
        }

        Project project = Project.builder()
                                 .name(request.name())
                                 .build();
        project = projectRepository.save(project);
        log.info("ProjectServiceImpl.createProject persisted new projectId={}", project.getId());

        ProjectMemberId projectMemberId = new ProjectMemberId(project.getId(), ownerUserId);
        ProjectMember projectMember = ProjectMember.builder()
                                                   .id(projectMemberId)
                                                   .projectRole(ProjectRole.OWNER)
                                                   .acceptedAt(Instant.now())
                                                   .invitedAt(Instant.now())
                                                   .project(project)
                                                   .build();
        projectMemberRepository.save(projectMember);


        projectTemplateService.initializeProjectFromTemplate(project.getId());

        return projectMapper.toProjectResponse(project);
    }

    @Override
    @PreAuthorize("@security.canEditProject(#projectId)")
    public ProjectResponse updateProject(Long id, ProjectRequest request) {
        log.info("ProjectServiceImpl.updateProject called for projectId={}", id);
        log.debug("Project update payload: {}", request);
        Project project = getAccessibleProjectById(id);
        project.setName(request.name());
        ProjectResponse response = projectMapper.toProjectResponse(project);
        log.info("ProjectServiceImpl.updateProject completed for projectId={}", id);
        return response;
    }

    @Override
    public Void softDelete(Long id) {
        log.info("ProjectServiceImpl.softDelete called for projectId={}", id);
        Project project = getAccessibleProjectById(id);

        project.setDeletedAt(Instant.now());
        projectRepository.save(project);
        log.info("ProjectServiceImpl.softDelete marked deleted for projectId={}", id);

        return null;
    }

    @Override
    public boolean hasPermission(Long projectId, ProjectPermission permission) {

        return securityExpression.hasPermission(projectId,permission);
    }


    //Internal Function
    public Project getAccessibleProjectById(Long projectId) {
        Long userId = authUtil.getCurrentUserId();
        log.debug("ProjectServiceImpl.getAccessibleProjectById called for projectId={} userId={}", projectId, userId);
        return projectRepository.findAllAccessibleProjectsById(projectId, userId)
                                .orElseThrow(() -> new ResourceNotFoundException("Project", projectId.toString()));
    }

    private boolean canCreateNewProject() {
        Long userId = authUtil.getCurrentUserId();
        if (userId == null)
            return false;

        PlanDto plan = accountClient.getCurrentSubscribedPlanByUser();
        int maxAllowed = plan.maxProjects();
        int ownedCount = projectMemberRepository.countProjectOwnedByUser(userId);
        return ownedCount < maxAllowed;
    }
}
