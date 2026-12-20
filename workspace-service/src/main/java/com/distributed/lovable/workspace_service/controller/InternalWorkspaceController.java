package com.distributed.lovable.workspace_service.controller;

import com.distributed.lovable.workspace_service.service.ProjectFileService;
import com.distributed.lovable.workspace_service.service.ProjectService;
import com.distributed_lovable.common_lib.dto.FileTreeDto;
import com.distributed_lovable.common_lib.enums.ProjectPermission;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RequiredArgsConstructor
@RestController
@RequestMapping("/internal/v1/")
public class InternalWorkspaceController {

    private final ProjectService projectService;
    private final ProjectFileService projectFileService;


    @GetMapping("projects/{projectId}/files/tree")
    public FileTreeDto getFileTree(@PathVariable Long projectID)
    {
        return projectFileService.getFileTree(projectID);
    }

    @GetMapping("projects/{projectId}/files/content")
    public String getFileContent(@PathVariable Long projectID, @RequestParam String path)
    {
        return projectFileService.getFileContent(projectID,path);
    }

    @GetMapping("projects/{projectId}/permission/check")
    public boolean checkProjectPermission(@PathVariable Long projectId,
                                          @RequestParam ProjectPermission permission)
    {
        return projectService.hasPermission(projectId,permission);
    }

}
