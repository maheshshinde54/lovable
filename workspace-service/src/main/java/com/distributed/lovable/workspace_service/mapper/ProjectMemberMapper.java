package com.distributed.lovable.workspace_service.mapper;

import com.distributed.lovable.workspace_service.dto.member.MemberResponse;
import com.distributed.lovable.workspace_service.entity.ProjectMember;
import com.distributed_lovable.common_lib.dto.UserDto;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface ProjectMemberMapper {
    @Mapping(target = "userId", source = "id")
    @Mapping(target = "projectRole", constant = "OWNER")
    MemberResponse toProjectMemberResponseFromOwner(UserDto owner);

    @Mapping(target = "userId", source = "id.userId")
    MemberResponse toProjectMemberResponseFromMember(ProjectMember projectMember);


}
