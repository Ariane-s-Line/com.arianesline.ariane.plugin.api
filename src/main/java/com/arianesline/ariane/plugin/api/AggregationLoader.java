package com.arianesline.ariane.plugin.api;

import com.arianesline.cavelib.api.AggregationDocument;
import com.arianesline.cavelib.api.AggregationFiles;
import com.arianesline.cavelib.api.CaveSurveyInterface;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.function.Supplier;

/** Asynchronous entry point supplied by the editor for opening an aggregation in the current window. */
public final class AggregationLoader {
    /** Implemented by the host. Dispatch editor changes to the FX thread as needed. */
    @FunctionalInterface
    public interface Host {
        /**
         * Display the document, resolving its members against the absolute member root.
         * Complete with the merged survey when displayed. Report individual member failures
         * via its aggregation metadata, and fail the stage if the whole open fails.
         * The source is present only when the caller opened a file.
         */
        CompletionStage<CaveSurveyInterface> open(
                AggregationDocument document, Path memberRoot, Optional<Path> sourceFile);
    }

    private final Executor worker;
    private final Host host;

    /** The editor supplies its background executor and its current-window display operation. */
    public AggregationLoader(Executor worker, Host host) {
        this.worker = Objects.requireNonNull(worker, "worker");
        this.host = Objects.requireNonNull(host, "host");
    }

    /** Read an AGR on the worker, using its containing directory to locate members. */
    public CompletionStage<CaveSurveyInterface> load(Path agrFile) {
        Path source = agrFile.toAbsolutePath().normalize();
        return submit(() -> {
            try {
                return host.open(AggregationFiles.read(source), source.getParent(), Optional.of(source));
            } catch (IOException e) {
                throw new CompletionException(e);
            }
        });
    }

    /** Open an immutable document directly. This overload never creates an AGR file. */
    public CompletionStage<CaveSurveyInterface> load(AggregationDocument document, Path memberRoot) {
        Objects.requireNonNull(document, "document");
        Path root = memberRoot.toAbsolutePath().normalize();
        return submit(() -> host.open(document, root, Optional.empty()));
    }

    private CompletionStage<CaveSurveyInterface> submit(Supplier<CompletionStage<CaveSurveyInterface>> open) {
        try {
            return CompletableFuture.supplyAsync(open, worker).thenCompose(stage -> stage);
        } catch (RejectedExecutionException e) {
            return CompletableFuture.failedFuture(e);
        }
    }
}
