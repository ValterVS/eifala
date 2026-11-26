package br.com.eifala.workspace.application;

/** A workspace-scoped operation was requested before any workspace was selected for the session. */
public class WorkspaceNotSelectedException extends RuntimeException {

    public WorkspaceNotSelectedException() {
        super("No workspace selected");
    }
}
