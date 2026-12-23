package com.fencing.scores.desktop.actions;

@FunctionalInterface
public interface ActionDispatcher {
    void dispatch(DesktopActions.Action action);
}
