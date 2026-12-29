package com.shumai.taczpip.client;

/** Screen projection of the optical center and its eye-relative pupil center. */
public record EyeProjection(float centerX,float centerY,float pupilX,float pupilY,boolean visible,float depth) {
    public EyeProjection(float centerX,float centerY,float pupilX,float pupilY,boolean visible) {
        this(centerX,centerY,pupilX,pupilY,visible,0);
    }
    public static final EyeProjection CLOSED=new EyeProjection(0,0,0,0,false);
    public boolean finite() {
        return Float.isFinite(centerX)&&Float.isFinite(centerY)&&Float.isFinite(pupilX)&&Float.isFinite(pupilY)&&Float.isFinite(depth);
    }
}
