package com.distributed.lovable.workspace_service.mapper;


import com.distributed.lovable.workspace_service.entity.ProjectFile;
import com.distributed_lovable.common_lib.dto.FileNode;
import org.mapstruct.Mapper;

import java.util.List;

@Mapper(componentModel = "spring")
public interface ProjectFileMapper {
    List<FileNode> toListOfFileNode(List<ProjectFile> projectFiles);
}
