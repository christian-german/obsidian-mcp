package io.github.christiangerman.obsidianmcp.vault;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import io.github.christiangerman.obsidianmcp.config.ObsidianProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class VaultServiceTest {

    @TempDir
    Path vault;

    private VaultService service;

    @BeforeEach
    void setUp() {
        service = new VaultService(new ObsidianProperties(vault));
    }

    @Test
    void listsRootAndNestedDirectory() throws IOException {
        Path projects = Files.createDirectory(vault.resolve("Projects"));
        Files.writeString(vault.resolve("Welcome.md"), "Welcome", StandardCharsets.UTF_8);
        Files.writeString(projects.resolve("Roadmap.md"), "Roadmap", StandardCharsets.UTF_8);

        assertThat(service.listRoot()).containsExactly(
                new VaultEntry("Projects", "Projects", true, 0),
                new VaultEntry("Welcome.md", "Welcome.md", false, 7));
        assertThat(service.listDirectory("Projects")).containsExactly(
                new VaultEntry("Roadmap.md", "Projects/Roadmap.md", false, 7));
    }

    @Test
    void listsTheDirectoryTreeWithoutNotesOrOtherFiles() throws IOException {
        Path projects = Files.createDirectories(vault.resolve("Projects/2026"));
        Files.createDirectory(vault.resolve("Archive"));
        Files.writeString(vault.resolve("Welcome.md"), "Welcome", StandardCharsets.UTF_8);
        Files.writeString(projects.resolve("Roadmap.md"), "Roadmap", StandardCharsets.UTF_8);

        assertThat(service.listDirectoryTree()).containsExactly(
                "Archive",
                "Projects",
                "Projects/2026");
    }

    @Test
    void readsAFile() throws IOException {
        Files.writeString(vault.resolve("Note.md"), "# A note\nContent", StandardCharsets.UTF_8);

        assertThat(service.readFile("Note.md")).isEqualTo("# A note\nContent");
    }

    @Test
    void searchesUtf8DocumentsRecursivelyAndIgnoresCase() throws IOException {
        Path folder = Files.createDirectory(vault.resolve("Folder"));
        Files.writeString(vault.resolve("First.md"), "Nothing\nNeedle here", StandardCharsets.UTF_8);
        Files.writeString(folder.resolve("Second.md"), "another NEEDLE", StandardCharsets.UTF_8);
        Files.write(vault.resolve("image.bin"), new byte[] {(byte) 0xC3, (byte) 0x28});

        assertThat(service.search("needle")).containsExactly(
                new SearchMatch("First.md", 2, "Needle here"),
                new SearchMatch("Folder/Second.md", 1, "another NEEDLE"));
    }

    @Test
    void appendsExactContentToAnExistingMarkdownNote() throws IOException {
        Path note = vault.resolve("Note.md");
        Files.writeString(note, "Start", StandardCharsets.UTF_8);

        assertThat(service.appendToNote("Note.md", "\nAdded"))
                .isEqualTo(new WriteResult("Note.md", 6));
        assertThat(Files.readString(note, StandardCharsets.UTF_8)).isEqualTo("Start\nAdded");
    }

    @Test
    void createsANoteInASpecificDirectoryAndAddsMarkdownExtension() throws IOException {
        Path projects = Files.createDirectory(vault.resolve("Projects"));

        assertThat(service.createNote("Projects", "New note", "# New note"))
                .isEqualTo(new WriteResult("Projects/New note.md", 10));
        assertThat(Files.readString(projects.resolve("New note.md"), StandardCharsets.UTF_8))
                .isEqualTo("# New note");
    }

    @Test
    void createsADirectoryAndMissingParentsIdempotently() {
        assertThat(service.createDirectory("Projects/2026/Ideas"))
                .isEqualTo(new DirectoryResult("Projects/2026/Ideas", true));
        assertThat(Files.isDirectory(vault.resolve("Projects/2026/Ideas"))).isTrue();

        assertThat(service.createDirectory("Projects/2026/Ideas"))
                .isEqualTo(new DirectoryResult("Projects/2026/Ideas", false));
    }

    @Test
    void rejectsInvalidDirectoryCreationPaths() throws IOException {
        Files.writeString(vault.resolve("Existing.md"), "content", StandardCharsets.UTF_8);

        assertThatThrownBy(() -> service.createDirectory(""))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("blank");
        assertThatThrownBy(() -> service.createDirectory("../Outside"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("escapes");
        assertThatThrownBy(() -> service.createDirectory("Existing.md"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("not a directory");
    }

    @Test
    void rejectsDirectoryCreationThroughASymlinkOutsideTheVault() throws IOException {
        Path outside = Files.createTempDirectory(vault.getParent(), "outside-vault-");
        Path link = vault.resolve("Outside");
        try {
            Files.createSymbolicLink(link, outside);

            assertThatThrownBy(() -> service.createDirectory("Outside/New folder"))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("escapes");
            assertThat(outside.resolve("New folder")).doesNotExist();
        }
        finally {
            Files.deleteIfExists(link);
            Files.deleteIfExists(outside);
        }
    }

    @Test
    void neverOverwritesAnExistingNote() throws IOException {
        Path projects = Files.createDirectory(vault.resolve("Projects"));
        Files.writeString(projects.resolve("Existing.md"), "Original", StandardCharsets.UTF_8);

        assertThatThrownBy(() -> service.createNote("Projects", "Existing.md", "Replacement"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("already exists");
        assertThat(Files.readString(projects.resolve("Existing.md"), StandardCharsets.UTF_8))
                .isEqualTo("Original");
    }

    @Test
    void rejectsDirectoryComponentsInANoteName() throws IOException {
        Files.createDirectory(vault.resolve("Projects"));

        assertThatThrownBy(() -> service.createNote("Projects", "../Outside", "content"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("without directories");
    }

    @Test
    void rejectsPathsOutsideTheVault() throws IOException {
        Path outside = vault.getParent().resolve("outside.md");
        Files.writeString(outside, "outside", StandardCharsets.UTF_8);

        assertThatThrownBy(() -> service.readFile("../outside.md"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("escapes");
        assertThatThrownBy(() -> service.readFile(outside.toString()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("relative");
    }

    @Test
    void deletesAnExistingMarkdownNote() throws IOException {
        Path folder = Files.createDirectory(vault.resolve("Projects"));
        Path note = Files.writeString(folder.resolve("Roadmap.MD"), "Roadmap");

        assertThat(service.deleteNote("Projects/Roadmap.MD"))
                .isEqualTo(new DeleteResult("Projects/Roadmap.MD"));
        assertThat(note).doesNotExist();
        assertThat(folder).isDirectory();
    }

    @Test
    void rejectsDeletionOfAttachmentsAndDirectories() throws IOException {
        Path attachment = Files.writeString(vault.resolve("attachment.txt"), "Attachment");
        Path directory = Files.createDirectory(vault.resolve("Folder.md"));

        assertThatThrownBy(() -> service.deleteNote("attachment.txt"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Markdown note");
        assertThatThrownBy(() -> service.deleteNote("Folder.md"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Markdown note");

        assertThat(attachment).exists();
        assertThat(directory).isDirectory();
    }

    @Test
    void rejectsDeletionThroughSymbolicLinks(@TempDir Path outside) throws IOException {
        Path note = Files.writeString(vault.resolve("Note.md"), "Note");
        Files.createSymbolicLink(vault.resolve("Alias.md"), note);
        Path outsideNote = Files.writeString(outside.resolve("Outside.md"), "Outside");
        Files.createSymbolicLink(vault.resolve("Outside"), outside);

        assertThatThrownBy(() -> service.deleteNote("Alias.md"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Markdown note");
        assertThatThrownBy(() -> service.deleteNote("Outside/Outside.md"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("escapes");

        assertThat(note).exists();
        assertThat(outsideNote).exists();
    }

    @Test
    void rejectsNonMarkdownWrites() throws IOException {
        Files.writeString(vault.resolve("data.txt"), "content", StandardCharsets.UTF_8);

        assertThatThrownBy(() -> service.appendToNote("data.txt", "more"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Markdown note");
    }
}
