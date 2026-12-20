package com.distributed.lovable.workspace_service.service.impl;

import com.distributed.lovable.workspace_service.dto.project.FileContentResponse;
import com.distributed.lovable.workspace_service.entity.Project;
import com.distributed.lovable.workspace_service.entity.ProjectFile;
import com.distributed.lovable.workspace_service.mapper.ProjectFileMapper;
import com.distributed.lovable.workspace_service.repository.ProjectFileRepository;
import com.distributed.lovable.workspace_service.repository.ProjectRepository;
import com.distributed.lovable.workspace_service.service.ProjectFileService;
import com.distributed_lovable.common_lib.dto.FileNode;
import com.distributed_lovable.common_lib.dto.FileTreeDto;
import com.distributed_lovable.common_lib.error.ResourceNotFoundException;
import io.minio.GetObjectArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.net.URLConnection;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class ProjectFileServiceImpl implements ProjectFileService {
    private static final String BUCKET_NAME = "project-storage";
    private final ProjectRepository projectRepository;
    private final ProjectFileRepository projectFileRepository;
    private final MinioClient minioClient;
    private final ProjectFileMapper projectFileMapper;
    @Value("${minio.project-bucket}")
    private String projectBucket;

    @Override
    public FileTreeDto getFileTree(Long projectId) {
        log.info("ProjectFileServiceImpl.getFileTree called projectId={} ", projectId);

        List<ProjectFile> projectFileList = projectFileRepository.findByProjectId(projectId);
        List<FileNode> projectFileNode = projectFileMapper.toListOfFileNode(projectFileList);
        return new FileTreeDto(projectFileNode);
    }

    @Override
    public String getFileContent(Long projectId, String path) {
        log.info("ProjectFileServiceImpl.getFile called projectId={} path={} ", projectId, path);
        String objectName = projectId + "/" + path;
        try (
                InputStream is = minioClient.getObject(
                        GetObjectArgs.builder()
                                     .bucket(BUCKET_NAME)
                                     .object(objectName)
                                     .build())) {

           return   new String(is.readAllBytes(), StandardCharsets.UTF_8);
        } catch (Exception e) {
            log.error("Failed to read file: {}/{}", projectId, path, e);
            throw new RuntimeException("Failed to read file content", e);
        }
    }

    @Override
    public void saveFile(Long projectId, String filePath, String content) {
        log.info("Saving files: {}", filePath);

        Project project = projectRepository.findById(projectId)
                                           .orElseThrow(() -> new ResourceNotFoundException("Project", projectId.toString()));

        String cleanPath = filePath.startsWith("/") ? filePath.substring(1) : filePath;
        String objectKey = projectId + "/" + cleanPath;

        try {
            byte[] contentBytes = content.getBytes(StandardCharsets.UTF_8);
            InputStream inputStream = new ByteArrayInputStream(contentBytes);

            //saving file content
            minioClient.putObject(PutObjectArgs.builder()
                                               .bucket(projectBucket)
                                               .object(objectKey)
                                               .stream(inputStream, contentBytes.length, -1)
                                               .contentType(determineContentType(cleanPath))
                                               .build());

            //saving metaData
            ProjectFile file = projectFileRepository.findByProjectIdAndPath(projectId, cleanPath)
                                                    .orElseGet(() -> ProjectFile.builder()
                                                                                .project(project)
                                                                                .path(cleanPath)
                                                                                .minioObjectKey(objectKey)
                                                                                .createdAt(Instant.now())
                                                                                .build());
            file.setUpdatedAt(Instant.now());
            projectFileRepository.save(file);

            log.info("Saved file : {}", file);

        } catch (Exception e) {

            log.error("unable to save file {}/{}", projectId, cleanPath, e);
            throw new RuntimeException("Failed to save file", e);
        }

    }

    private String determineContentType(String path) {
        String type = URLConnection.guessContentTypeFromName(path);
        if (type != null) return type;
        if (path.endsWith(".jsx") || path.endsWith(".ts") || path.endsWith(".tsx")) return "text/javascript";
        if (path.endsWith(".css")) return "text/css";

        return "text/plain";
    }

}
