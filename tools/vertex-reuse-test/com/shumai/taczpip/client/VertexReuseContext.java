package com.shumai.taczpip.client;
public class VertexReuseContext {
    public record Entry(Object owner, boolean replay) {}
    public static Entry entry;
    public static long frame;
    public static GunClip clip;
    static Entry current() { return entry; }
    static long frame() { return frame; }
}
