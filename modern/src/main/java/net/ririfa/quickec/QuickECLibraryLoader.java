package net.ririfa.quickec;

import io.papermc.paper.plugin.loader.PluginClasspathBuilder;
import io.papermc.paper.plugin.loader.PluginLoader;
import io.papermc.paper.plugin.loader.library.impl.MavenLibraryResolver;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.eclipse.aether.artifact.DefaultArtifact;
import org.eclipse.aether.graph.Dependency;
import org.eclipse.aether.repository.RemoteRepository;

public final class QuickECLibraryLoader implements PluginLoader {
    @Override
    public void classloader(final PluginClasspathBuilder classpathBuilder) {
        final YamlConfiguration libraries = this.loadLibraries();
        final MavenLibraryResolver resolver = new MavenLibraryResolver();

        for (final String coordinate : libraries.getStringList("dependencies")) {
            resolver.addDependency(new Dependency(new DefaultArtifact(coordinate), null));
        }

        final ConfigurationSection repositories = libraries.getConfigurationSection("repositories");
        if (repositories != null) {
            final Set<String> repositoryUrls = new HashSet<>();
            for (final String name : repositories.getKeys(false)) {
                final String url = repositories.getString(name);
                if (url != null && !"file".equalsIgnoreCase(URI.create(url).getScheme()) && repositoryUrls.add(url)) {
                    resolver.addRepository(new RemoteRepository.Builder(
                        name,
                        "default",
                        url
                    ).build());
                }
            }
        }

        classpathBuilder.addLibrary(resolver);
    }

    private YamlConfiguration loadLibraries() {
        try (InputStream stream = QuickECLibraryLoader.class.getResourceAsStream("/paper-libraries.json")) {
            if (stream == null) {
                throw new IllegalStateException("Missing paper-libraries.json");
            }
            return YamlConfiguration.loadConfiguration(new InputStreamReader(stream, StandardCharsets.UTF_8));
        } catch (final IOException exception) {
            throw new IllegalStateException("Could not read paper-libraries.json", exception);
        }
    }
}
