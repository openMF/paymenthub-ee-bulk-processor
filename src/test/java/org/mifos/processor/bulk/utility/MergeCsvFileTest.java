package org.mifos.processor.bulk.utility;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** PHEE-507: a failed merge returned null, and the merge carried on without one sub-batch's results. */
class MergeCsvFileTest {

    @TempDir
    Path dir;

    @Test
    void appendsTheSecondFilesRowsWithoutItsHeader() throws IOException {
        Path first = Files.writeString(dir.resolve("a.csv"), "id,amount\n1,10\n");
        Path second = Files.writeString(dir.resolve("b.csv"), "id,amount\n2,20\n3,30\n");

        assertThat(Utils.mergeCsvFile(first.toString(), second.toString())).isEqualTo(first.toString());
        assertThat(Files.readString(first)).isEqualTo("id,amount\n1,10\n2,20\n3,30\n");
    }

    @Test
    void aFailedMergeThrowsAndNamesTheFiles() throws IOException {
        Path first = Files.writeString(dir.resolve("a.csv"), "id,amount\n1,10\n");
        String missing = dir.resolve("missing.csv").toString();

        assertThatThrownBy(() -> Utils.mergeCsvFile(first.toString(), missing)).isInstanceOf(UncheckedIOException.class)
                .hasMessageContaining("missing.csv").hasMessageContaining("a.csv");
    }
}
