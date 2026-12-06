package dev.sdktui.tui;

import java.util.List;

import dev.sdktui.doctor.DoctorReport;

public record DoctorState(
        DoctorReport report,
        boolean loading,
        boolean loaded,
        int selected,
        boolean verbose) {

    public static DoctorState empty() {
        return new DoctorState(null, false, false, 0, false);
    }

    public List<String> rows() {
        return report == null ? List.of() : report.rows(verbose);
    }

    public DoctorState withReport(DoctorReport value) {
        return new DoctorState(value, loading, loaded, selected, verbose);
    }

    public DoctorState withLoading(boolean value) {
        return new DoctorState(report, value, loaded, selected, verbose);
    }

    public DoctorState withLoaded(boolean value) {
        return new DoctorState(report, loading, value, selected, verbose);
    }

    public DoctorState withSelected(int value) {
        return new DoctorState(report, loading, loaded, value, verbose);
    }

    public DoctorState withVerbose(boolean value) {
        return new DoctorState(report, loading, loaded, selected, value);
    }
}
