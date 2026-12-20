package com.distributed.lovable.workspace_service.controller;

import com.distributed.lovable.workspace_service.dto.project.FileContentResponse;
import com.distributed.lovable.workspace_service.service.ProjectFileService;
import com.distributed_lovable.common_lib.dto.FileTreeDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/projects/{projectId}/files")
public class FileController {
    private final ProjectFileService projectFileService;

    @GetMapping
    public ResponseEntity<FileTreeDto> getFileTree(@PathVariable Long projectId) {
        log.info("FileController.getFileTree called for projectId={}", projectId);
        return ResponseEntity.ok(projectFileService.getFileTree(projectId));
    }

    @GetMapping("/content")
    public ResponseEntity<String> getFile(@PathVariable Long projectId, @RequestParam String path) {
        log.info("FileController.getFile called for projectId={} path={}", projectId, path);
        return ResponseEntity.ok(projectFileService.getFileContent(projectId, path));
    }
}
