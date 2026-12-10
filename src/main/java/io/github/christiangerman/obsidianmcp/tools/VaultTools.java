package io.github.christiangerman.obsidianmcp.tools;

import io.github.christiangerman.obsidianmcp.vault.DeleteResult;
import io.github.christiangerman.obsidianmcp.vault.DirectoryResult;
import io.github.christiangerman.obsidianmcp.vault.SearchResult;
import io.github.christiangerman.obsidianmcp.vault.VaultDirectoryTree;
import io.github.christiangerman.obsidianmcp.vault.VaultListing;
import io.github.christiangerman.obsidianmcp.vault.VaultService;
import io.github.christiangerman.obsidianmcp.vault.WriteResult;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.ai.mcp.annotation.McpTool.McpAnnotations;
import org.springframework.stereotype.Component;

@Component
public class VaultTools {

    private final VaultService vaultService;

    public VaultTools(VaultService vaultService) {
        this.vaultService = vaultService;
    }

    @McpTool(
            name = "list_vault_root",
            description = "Lists all files and directories at the root of the Obsidian vault.",
            generateOutputSchema = true,
            annotations = @McpAnnotations(readOnlyHint = true, openWorldHint = false)
    )
    public VaultListing listVaultRoot() {
        return new VaultListing(vaultService.listRoot());
    }

    @McpTool(
            name = "list_vault_directory",
            description = "Lists all files and directories directly inside a vault directory.",
            generateOutputSchema = true,
            annotations = @McpAnnotations(readOnlyHint = true, openWorldHint = false)
    )
    public VaultListing listVaultDirectory(@McpToolParam(description = "Directory path relative to the vault root.") String path) {
        return new VaultListing(vaultService.listDirectory(path));
    }

    @McpTool(
            name = "list_vault_tree",
            description = "Lists every directory in the Obsidian vault recursively. Notes and other files are omitted.",
            generateOutputSchema = true,
            annotations = @McpAnnotations(readOnlyHint = true, openWorldHint = false)
    )
    public VaultDirectoryTree listVaultTree() {
        return new VaultDirectoryTree(vaultService.listDirectoryTree());
    }

    @McpTool(
            name = "read_vault_file",
            description = "Returns the UTF-8 content of a file in the Obsidian vault.",
            annotations = @McpAnnotations(readOnlyHint = true, openWorldHint = false)
    )
    public String readVaultFile(@McpToolParam(description = "File path relative to the vault root.") String path) {
        return vaultService.readFile(path);
    }

    @McpTool(
            name = "search_vault",
            description = "Finds case-insensitive literal text matches in UTF-8 documents across the vault.",
            generateOutputSchema = true,
            annotations = @McpAnnotations(readOnlyHint = true, openWorldHint = false)
    )
    public SearchResult searchVault(@McpToolParam(description = "Literal text to find in vault documents.") String text) {
        return new SearchResult(vaultService.search(text));
    }

    @McpTool(
            name = "insert_note_content",
            description = "Appends content to an existing Markdown note in the Obsidian vault.",
            generateOutputSchema = true,
            annotations = @McpAnnotations(destructiveHint = false, openWorldHint = false)
    )
    public WriteResult insertNoteContent(
            @McpToolParam(description = "Markdown note path relative to the vault root.") String path,
            @McpToolParam(description = "Exact content to append to the note.") String content) {
        return vaultService.appendToNote(path, content);
    }

    @McpTool(name = "create_note",
            description = "Creates a new Markdown note inside an existing vault directory.",
            generateOutputSchema = true,
            annotations = @McpAnnotations(destructiveHint = false, openWorldHint = false)
    )
    public WriteResult createNote(
            @McpToolParam(description = "Directory path relative to the vault root. Use an empty string for the root.") String directory,
            @McpToolParam(description = "Note file name. The .md extension is added when omitted.") String name,
            @McpToolParam(description = "Initial UTF-8 content of the note.") String content) {
        return vaultService.createNote(directory, name, content);
    }

    @McpTool(name = "delete_note",
            description = "Permanently deletes an existing Markdown note from the Obsidian vault.",
            generateOutputSchema = true,
            annotations = @McpAnnotations(destructiveHint = true, openWorldHint = false)
    )
    public DeleteResult deleteNote(
            @McpToolParam(description = "Markdown note path relative to the vault root, including the .md extension.") String path) {
        return vaultService.deleteNote(path);
    }

    @McpTool(name = "create_vault_folder",
            description = "Creates a directory and any missing parent directories in the Obsidian vault.",
            generateOutputSchema = true,
            annotations = @McpAnnotations(destructiveHint = false, idempotentHint = true, openWorldHint = false)
    )
    public DirectoryResult createVaultFolder(@McpToolParam(description = "Directory path relative to the vault root.") String path) {
        return vaultService.createDirectory(path);
    }
}
