package com.cleanroommc.modularui.screen.rendering;

/** The depth policy of a widget subtree. AUTO retains the surrounding pass. */
public enum DepthMode {
    AUTO, FLAT, ISOLATED_3D, PRESERVE_3D, OVERLAY
}
