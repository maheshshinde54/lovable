package com.distributed.lovable.intelligence_service.llm.tools;

import com.distributed.lovable.intelligence_service.client.WorkspaceClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;

import java.util.ArrayList;
import java.util.List;

@Slf4j
@RequiredArgsConstructor
public class CodeGenerationTools {

    private final Long projectId;
    private final WorkspaceClient workspaceClient;

    @Tool(name = "read_files", description = "Read the content of files. Always pass all required file paths in a single tool call (e.g. ['src/App.tsx', 'src/index.css']). Do not call this tool consecutively. Only input file names present inside the FILE_TREE.")
    public List<String> readFiles(
            @ToolParam(description = "List of all relative paths to read at once (e.g., ['src/App.tsx', 'src/index.css'])")
                                      List<String> paths)
    {
        List<String> result = new ArrayList<>();

        for (String path : paths)
        {
            String cleanPath = path.startsWith("/") ? path.substring(1) : path;
            log.info("Requested file : {}", cleanPath);

            String content = workspaceClient.getFileContent(projectId,cleanPath);


            result.add(String.format("----START OF FILE: %s --\n%s\n---END OF FILE", cleanPath, content));
        }
        return result;
    }
}
