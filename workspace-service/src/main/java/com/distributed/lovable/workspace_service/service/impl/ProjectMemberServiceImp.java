package com.distributed.lovable.workspace_service.service.impl;

import com.distributed.lovable.workspace_service.client.AccountClient;
import com.distributed.lovable.workspace_service.dto.member.InviteMemberRequest;
import com.distributed.lovable.workspace_service.dto.member.MemberResponse;
import com.distributed.lovable.workspace_service.dto.member.UpdateMemberRoleRequest;
import com.distributed.lovable.workspace_service.entity.Project;
import com.distributed.lovable.workspace_service.entity.ProjectMember;
import com.distributed.lovable.workspace_service.entity.ProjectMemberId;
import com.distributed.lovable.workspace_service.mapper.ProjectMemberMapper;
import com.distributed.lovable.workspace_service.repository.ProjectMemberRepository;
import com.distributed.lovable.workspace_service.repository.ProjectRepository;
import com.distributed.lovable.workspace_service.service.ProjectMemberService;
import com.distributed_lovable.common_lib.dto.UserDto;
import com.distributed_lovable.common_lib.security.AuthUtil;
import jakarta.transaction.Transactional;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.connection.RedisInvalidSubscriptionException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;

@Slf4j
@Service
@FieldDefaults(makeFinal = true, level = AccessLevel.PRIVATE)
@RequiredArgsConstructor
@Transactional
public class ProjectMemberServiceImp implements ProjectMemberService {

    ProjectMemberRepository projectMemberRepository;
    ProjectRepository projectRepository;
    ProjectMemberMapper projectMemberMapper;
    AuthUtil authUtil;
    AccountClient accountClient;


    @Override
    @PreAuthorize("@security.canViewMembers(#projectId)")
    public List<MemberResponse> getProjectMembers(Long projectId, Long userId) {
        log.info("ProjectMemberServiceImp.getProjectMembers called projectId={} userId={}", projectId, userId);
        Project project = getAccessibleProjectById(projectId, userId);
        log.debug("ProjectMemberServiceImp.getProjectMembers verified access for projectId={} userId={} projectName={}", projectId, userId, project.getName());
        return projectMemberRepository.findByIdProjectId(projectId)
                                      .stream()
                                      .map(projectMemberMapper::toProjectMemberResponseFromMember)
                                      .toList();
    }

    @Override
    @PreAuthorize("@security.canManageMembers(#projectId)")
    public MemberResponse inviteMember(Long projectId, InviteMemberRequest request, Long userId) {
        Project project = getAccessibleProjectById(projectId, userId);
        log.info("ProjectMemberServiceImp.inviteMember called projectId={} userId={} inviteUser={}", projectId, userId, request.userName());

        UserDto invitee = accountClient.getUserByEmail(request.userName())
                                       .orElseThrow(() -> new RedisInvalidSubscriptionException("user with userId not found={}" + userId.toString()));


        if (invitee.id()
                   .equals(userId)) {
            log.warn("ProjectMemberServiceImp.inviteMember rejected self-invitation userId={}", userId);
            throw new RuntimeException("Can not invite your self");
        }
        ProjectMemberId projectMemberId = new ProjectMemberId(projectId, invitee.id());
        if (projectMemberRepository.existsById(projectMemberId)) {
            log.warn("ProjectMemberServiceImp.inviteMember rejected duplicate invitation projectId={} inviteeId={}", projectId, invitee.id());
            throw new RuntimeException("Can not invite once again");
        }
        ProjectMember member = ProjectMember.builder()
                                            .id(projectMemberId)
                                            .project(project)
                                            .projectRole(request.role())
                                            .invitedAt(Instant.now())
                                            .build();
        projectMemberRepository.save(member);
        log.info("ProjectMemberServiceImp.inviteMember successfully invited memberId={} to projectId={}", invitee.id(), projectId);

        return projectMemberMapper.toProjectMemberResponseFromMember(member);
    }

    @Override
    @PreAuthorize("@security.canManageMembers(#projectId)")
    public MemberResponse updateMemberRole(Long projectId, Long memberId, UpdateMemberRoleRequest request, Long userId) {
        log.info("ProjectMemberServiceImp.updateMemberRole called projectId={} memberId={} newRole={}", projectId, memberId, request.role());
        Project project = getAccessibleProjectById(projectId, userId);

        ProjectMemberId projectMemberId = new ProjectMemberId(projectId, memberId);
        ProjectMember projectMember = projectMemberRepository.findById(projectMemberId)
                                                             .orElseThrow();
        projectMember.setProjectRole(request.role());
        projectMemberRepository.save(projectMember);
        log.info("ProjectMemberServiceImp.updateMemberRole updated role for memberId={} in projectId={}", memberId, projectId);
        return projectMemberMapper.toProjectMemberResponseFromMember(projectMember);
    }

    @Override
    @PreAuthorize("@security.canManageMembers(#projectId)")
    public void removeProjectMember(Long projectId, Long memberId, Long userId) {
        log.info("ProjectMemberServiceImp.removeProjectMember called projectId={} memberId={}", projectId, memberId);
        // 1. Get project and verify the requester is the OWNER
        Project project = getAccessibleProjectById(projectId, userId);

        // 2. Prevent owner from removing themselves (Optional but recommended)
        if (memberId.equals(userId)) {
            log.warn("ProjectMemberServiceImp.removeProjectMember rejected self-removal userId={}", userId);
            throw new RuntimeException("You cannot remove yourself from your own project.");
        }

        // 3. Create the ID and check if the member actually exists
        ProjectMemberId projectMemberId = new ProjectMemberId(projectId, memberId);

        if (!projectMemberRepository.existsById(projectMemberId)) {
            log.warn("ProjectMemberServiceImp.removeProjectMember member not found projectId={} memberId={}", projectId, memberId);
            throw new RuntimeException("Member not found in this project.");
        }

        // 4. Perform the deletion
        projectMemberRepository.deleteById(projectMemberId);
        log.info("ProjectMemberServiceImp.removeProjectMember successfully removed memberId={} from projectId={}", memberId, projectId);
    }

    //Internal Function
    public Project getAccessibleProjectById(Long projectId, Long userId) {
        log.debug("ProjectMemberServiceImp.getAccessibleProjectById called projectId={} userId={}", projectId, userId);
        return projectRepository.findAllAccessibleProjectsById(projectId, userId)
                                .orElseThrow();
    }
}
