package io.github.christiangerman.obsidianmcp.vault;

import java.io.IOException;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.OpenOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

import io.github.christiangerman.obsidianmcp.config.ObsidianProperties;
import org.springframework.stereotype.Service;

@Service
public class VaultService {

    private static final OpenOption[] APPEND_OPTIONS = {
            StandardOpenOption.WRITE,
            StandardOpenOption.APPEND
    };

    private final Path configuredRoot;

    public VaultService(ObsidianProperties properties) {
        if (properties.vault() == null) {
            throw new IllegalArgumentException("obsidian-mcp.vault must be configured");
        }
        this.configuredRoot = properties.vault().toAbsolutePath().normalize();
    }

    public List<VaultEntry> listRoot() {
        return listDirectory("");
    }

    public List<VaultEntry> listDirectory(String relativePath) {
        Path directory = resolveExisting(relativePath);
        if (!Files.isDirectory(directory)) {
            throw new IllegalArgumentException("Vault path is not a directory: " + relativePath);
        }

        try (Stream<Path> children = Files.list(directory)) {
            return children
                    .map(this::toEntry)
                    .sorted(Comparator.comparing(VaultEntry::directory).reversed()
                            .thenComparing(VaultEntry::name, String.CASE_INSENSITIVE_ORDER))
                    .toList();
        }
        catch (IOException exception) {
            throw accessFailure("Unable to list vault directory: " + relativePath, exception);
        }
    }

    public String readFile(String relativePath) {
        Path file = resolveExisting(relativePath);
        if (!Files.isRegularFile(file)) {
            throw new IllegalArgumentException("Vault path is not a file: " + relativePath);
        }

        try {
            return Files.readString(file, StandardCharsets.UTF_8);
        }
        catch (IOException exception) {
            throw accessFailure("Unable to read vault file: " + relativePath, exception);
        }
    }

    public List<SearchMatch> search(String text) {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("Search text must not be blank");
        }

        Path root = vaultRoot();
        String normalizedText = text.toLowerCase(Locale.ROOT);
        List<SearchMatch> matches = new ArrayList<>();

        try (Stream<Path> paths = Files.walk(root)) {
            paths.filter(path -> Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS))
                    .sorted()
                    .forEach(path -> searchFile(path, normalizedText, matches));
        }
        catch (IOException exception) {
            throw accessFailure("Unable to search the vault", exception);
        }

        return List.copyOf(matches);
    }

    public WriteResult appendToNote(String relativePath, String content) {
        if (content == null) {
            throw new IllegalArgumentException("Content must not be null");
        }
        Path note = resolveExisting(relativePath);
        if (!Files.isRegularFile(note)
                || !note.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".md")) {
            throw new IllegalArgumentException("Vault path is not a Markdown note: " + relativePath);
        }

        try {
            Files.writeString(note, content, StandardCharsets.UTF_8, APPEND_OPTIONS);
            return new WriteResult(toVaultPath(note), content.length());
        }
        catch (IOException exception) {
            throw accessFailure("Unable to append to vault note: " + relativePath, exception);
        }
    }

    public WriteResult createNote(String directoryPath, String noteName, String content) {
        if (noteName == null || noteName.isBlank()) {
            throw new IllegalArgumentException("Note name must not be blank");
        }
        if (content == null) {
            throw new IllegalArgumentException("Content must not be null");
        }

        Path requestedName = Path.of(noteName);
        if (requestedName.isAbsolute()
                || requestedName.getRoot() != null
                || requestedName.getNameCount() != 1
                || noteName.contains("/")
                || noteName.contains("\\")
                || noteName.equals(".")
                || noteName.equals("..")) {
            throw new IllegalArgumentException("Note name must be a file name without directories: " + noteName);
        }

        String markdownName = noteName.toLowerCase(Locale.ROOT).endsWith(".md")
                ? noteName
                : noteName + ".md";
        Path directory = resolveExisting(directoryPath);
        if (!Files.isDirectory(directory)) {
            throw new IllegalArgumentException("Vault path is not a directory: " + directoryPath);
        }
        Path note = directory.resolve(markdownName).normalize();
        if (!note.startsWith(directory) || !note.getParent().equals(directory)) {
            throw new IllegalArgumentException("Note path escapes the selected directory: " + noteName);
        }

        try {
            Files.writeString(
                    note,
                    content,
                    StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE_NEW,
                    StandardOpenOption.WRITE);
            return new WriteResult(toVaultPath(note), content.length());
        }
        catch (java.nio.file.FileAlreadyExistsException exception) {
            throw new IllegalArgumentException("Vault note already exists: " + toVaultPath(note), exception);
        }
        catch (IOException exception) {
            throw accessFailure("Unable to create vault note: " + toVaultPath(note), exception);
        }
    }

    private Path resolveExisting(String relativePath) {
        if (relativePath == null) {
            throw new IllegalArgumentException("Vault path must not be null");
        }

        Path requested = Path.of(relativePath);
        if (requested.isAbsolute()) {
            throw new IllegalArgumentException("Vault path must be relative: " + relativePath);
        }

        Path root = vaultRoot();
        Path candidate = root.resolve(requested).normalize();
        if (!candidate.startsWith(root)) {
            throw new IllegalArgumentException("Vault path escapes the configured vault: " + relativePath);
        }

        try {
            Path realPath = candidate.toRealPath();
            if (!realPath.startsWith(root)) {
                throw new IllegalArgumentException("Vault path escapes the configured vault: " + relativePath);
            }
            return realPath;
        }
        catch (IOException exception) {
            throw accessFailure("Vault path does not exist or cannot be accessed: " + relativePath, exception);
        }
    }

    private Path vaultRoot() {
        try {
            if (!Files.isDirectory(configuredRoot)) {
                throw new IllegalStateException("Configured vault is not a directory: " + configuredRoot);
            }
            return configuredRoot.toRealPath();
        }
        catch (IOException exception) {
            throw accessFailure("Configured vault cannot be accessed: " + configuredRoot, exception);
        }
    }

    private VaultEntry toEntry(Path path) {
        try {
            boolean directory = Files.isDirectory(path);
            return new VaultEntry(
                    path.getFileName().toString(),
                    toVaultPath(path),
                    directory,
                    directory ? 0 : Files.size(path));
        }
        catch (IOException exception) {
            throw accessFailure("Unable to inspect vault entry: " + path, exception);
        }
    }

    private void searchFile(Path path, String normalizedText, List<SearchMatch> matches) {
        try {
            List<String> lines = Files.readAllLines(path, StandardCharsets.UTF_8);
            for (int index = 0; index < lines.size(); index++) {
                String line = lines.get(index);
                if (line.toLowerCase(Locale.ROOT).contains(normalizedText)) {
                    matches.add(new SearchMatch(toVaultPath(path), index + 1, line));
                }
            }
        }
        catch (CharacterCodingException exception) {
            // Binary and non-UTF-8 files are not searchable Obsidian documents.
        }
        catch (IOException exception) {
            throw accessFailure("Unable to search vault file: " + toVaultPath(path), exception);
        }
    }

    private String toVaultPath(Path path) {
        return vaultRoot().relativize(path).toString().replace('\\', '/');
    }

    private IllegalStateException accessFailure(String message, IOException exception) {
        return new IllegalStateException(message, exception);
    }
}
