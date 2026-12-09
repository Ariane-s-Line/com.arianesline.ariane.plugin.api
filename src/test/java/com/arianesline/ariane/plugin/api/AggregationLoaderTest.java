package com.arianesline.ariane.plugin.api;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.arianesline.cavelib.api.*;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import javafx.beans.property.StringProperty;
import javafx.scene.Node;
import javafx.scene.image.Image;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

@DisplayName("Aggregation loader host contract")
class AggregationLoaderTest {
    @TempDir Path root;
    final ArrayDeque<Runnable> queue = new ArrayDeque<>();
    final AggregationDocument document = new AggregationDocument("Joined", "Meter", List.of(
            new AggregationDocument.Member(":north.tml", AggregationMemberType.TML),
            new AggregationDocument.Member(":surveys:south.tml", AggregationMemberType.TML)), List.of());

    @Test
    @DisplayName("Both overloads deliver the same ordered definition and wait for the host to display it")
    void equivalentRequests() throws Exception {
        var displays = new ArrayList<CompletableFuture<CaveSurveyInterface>>();
        var origins = new ArrayList<Optional<Path>>();
        var loader = new AggregationLoader(queue::add, (agr, base, source) -> {
            origins.add(source);
            assertThat(agr).isEqualTo(document);
            assertThat(agr.members()).extracting(m -> AggregationPaths.resolve(base, m.name()))
                    .containsExactly(root.resolve("north.tml"), root.resolve("surveys/south.tml"));
            var displayed = new CompletableFuture<CaveSurveyInterface>();
            displays.add(displayed);
            return displayed;
        });
        var objectLoad = loader.load(document, root).toCompletableFuture();
        assertThat(origins).isEmpty();
        queue.remove().run();
        assertThat(objectLoad).isNotDone();
        assertThat(root).isEmptyDirectory();
        Path file = root.resolve("different-name.agr");
        AggregationFiles.write(file, document);
        var fileLoad = loader.load(file).toCompletableFuture();
        queue.remove().run();
        assertThat(origins).containsExactly(Optional.empty(), Optional.of(file));
        assertThat(fileLoad).isNotDone();

        var survey = mock(CaveSurveyInterface.class);
        var result = mock(AggregationInterface.class, CALLS_REAL_METHODS);
        var failedMember = mock(AggregationMemberInterface.class);
        when(failedMember.hasError()).thenReturn(true);
        when(result.getMembers()).thenReturn(List.of(failedMember));
        when(survey.getAggregation()).thenReturn(Optional.of(result));
        displays.getFirst().complete(survey);
        assertThat(fileLoad).isNotDone();
        assertThat(objectLoad.join()).isSameAs(survey);
        assertThat(objectLoad.join().getAggregation().orElseThrow().getMembers().getFirst().hasError()).isTrue();
        assertThat(result.getSourceFile()).isEmpty();
        var fromFile = mock(AggregationInterface.class, CALLS_REAL_METHODS);
        when(fromFile.getFile()).thenReturn(file.toFile());
        var fileSurvey = mock(CaveSurveyInterface.class);
        when(fileSurvey.getAggregation()).thenReturn(Optional.of(fromFile));
        displays.getLast().complete(fileSurvey);
        assertThat(fileLoad.join().getAggregation().orElseThrow().getSourceFile()).contains(file.toFile());
    }

    @Test
    @DisplayName("File errors complete the request exceptionally before dispatching to the host")
    void readFailure() throws Exception {
        AggregationLoader.Host host = mock(AggregationLoader.Host.class);
        var loader = new AggregationLoader(queue::add, host);
        for (Path file : List.of(root.resolve("missing.agr"), Files.writeString(root.resolve("bad.agr"), "bad"))) {
            var stage = loader.load(file).toCompletableFuture();
            queue.remove().run();
            assertThatThrownBy(stage::join).isInstanceOf(CompletionException.class).hasCauseInstanceOf(IOException.class);
        }
        verifyNoInteractions(host);
    }

    @Test
    @DisplayName("Propagates whole-open failure from the host")
    void hostFailure() {
        var error = new IOException("Display failed");
        var loader = new AggregationLoader(queue::add, (agr, base, source) -> CompletableFuture.failedFuture(error));
        var stage = loader.load(document, root).toCompletableFuture();
        queue.remove().run();
        assertThatThrownBy(stage::join).hasCause(error);
    }

    @Test
    @DisplayName("An existing data server plugin inherits the optional callback")
    void existingPlugin() {
        var plugin = new ExistingPlugin();
        assertThatCode(() -> plugin.setAggregationLoader(new AggregationLoader(queue::add, mock(AggregationLoader.Host.class))))
                .doesNotThrowAnyException();
    }

    private static final class ExistingPlugin implements DataServerPlugin {
        public String getName() { return "Legacy"; }
        public PluginType getType() { return null; }
        public void showSettings() {}
        public File getSurveyFile() { return null; }
        public void setSurveyFile(File file) {}
        public StringProperty getCommandProperty() { return null; }
        public CaveSurveyInterface getSurvey() { return null; }
        public void setSurvey(CaveSurveyInterface survey) {}
        public void showUI() {}
        public Node getUINode() { return null; }
        public Image getIcon() { return null; }
        public void closeUI() {}
    }
}
