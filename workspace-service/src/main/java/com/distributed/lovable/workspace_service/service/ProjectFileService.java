package com.distributed.lovable.workspace_service.service;

import com.distributed.lovable.workspace_service.dto.project.FileContentResponse;
import com.distributed_lovable.common_lib.dto.FileTreeDto;

public interface ProjectFileService {
    FileTreeDto getFileTree(Long projectId);

    String getFileContent(Long projectId, String path);

    void saveFile(Long projectId, String filePath, String fileContent);
}



