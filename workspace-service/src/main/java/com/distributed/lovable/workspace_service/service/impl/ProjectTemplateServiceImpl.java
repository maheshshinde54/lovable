package com.distributed.lovable.workspace_service.service.impl;

import com.distributed.lovable.workspace_service.entity.Project;
import com.distributed.lovable.workspace_service.entity.ProjectFile;
import com.distributed.lovable.workspace_service.repository.ProjectFileRepository;
import com.distributed.lovable.workspace_service.repository.ProjectRepository;
import com.distributed.lovable.workspace_service.service.ProjectTemplateService;
import com.distributed_lovable.common_lib.error.ResourceNotFoundException;
import io.minio.*;
import io.minio.messages.Item;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.experimental.NonFinal;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@RequiredArgsConstructor
@Service
@Slf4j
@FieldDefaults(makeFinal = true, level = AccessLevel.PRIVATE)
public class ProjectTemplateServiceImpl implements ProjectTemplateService {

    static String TEMPLATE_BUCKET = "starter-projects";
    static String TEMPLATE_NAME = "react-vite-tailwind-daisyui-starter";
    MinioClient minioClient;
    ProjectFileRepository projectFileRepository;
    ProjectRepository projectRepository;
    @NonFinal
    @Value("${minio.project-bucket}")
    String targetBucket;

    @Override
    public void initializeProjectFromTemplate(Long projectId) {
        Project project = projectRepository.findById(projectId)
                                           .orElseThrow(
                                                   () -> new ResourceNotFoundException("Project", projectId.toString()));


        //Code get from Minio documentation
        try {
            Iterable<Result<Item>> results = minioClient.listObjects(
                    ListObjectsArgs.builder()
                                   .bucket(TEMPLATE_BUCKET)
                                   .prefix(TEMPLATE_NAME + "/")
                                   .recursive(true)
                                   .build()
            );

            List<ProjectFile> filesToSave = new ArrayList<>(); // for metadata in postgres db

            for (Result<Item> result : results) {
                Item item = result.get();
                String sourceKey = item.objectName();

                String cleanPath = sourceKey.replaceFirst(TEMPLATE_NAME + "/", "");
                String destKey = projectId + "/" + cleanPath;

                minioClient.copyObject(
                        CopyObjectArgs.builder()
                                      .bucket(targetBucket)
                                      .object(destKey)
                                      .source(
                                              CopySource.builder()
                                                        .bucket(TEMPLATE_BUCKET)
                                                        .object(sourceKey)
                                                        .build()
                                      )
                                      .build()
                );

                ProjectFile pf = ProjectFile.builder()
                                            .project(project)
                                            .path(cleanPath)
                                            .minioObjectKey(destKey)
                                            .createdAt(Instant.now())
                                            .updatedAt(Instant.now())
                                            .build();

                filesToSave.add(pf);
            }

            projectFileRepository.saveAll(filesToSave);

        } catch (Exception e) {
            throw new RuntimeException("Failed to initialize project from template", e);
        }

    }

}

