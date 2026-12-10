package dev.jupiter.client;

record AtlasProjection(double cosYaw, double sinYaw, double cosPitch, double sinPitch) {
    AtlasProjection(double yaw, double pitch) {
        this(Math.cos(yaw), Math.sin(yaw), Math.cos(pitch), Math.sin(pitch));
    }

    Coordinates unproject(double x, double y, double depth) {
        double vertical = y * cosPitch + depth * sinPitch;
        double horizontal = depth * cosPitch - y * sinPitch;
        double longitude = Math.atan2(x * cosYaw + horizontal * sinYaw, horizontal * cosYaw - x * sinYaw);
        double latitude = Math.asin(Math.clamp(vertical, -1, 1));
        return new Coordinates(longitude, latitude);
    }

    Point project(double longitude, double latitude) {
        double minorAxis = Math.cos(latitude);
        double x = Math.sin(longitude) * minorAxis;
        double z = Math.cos(longitude) * minorAxis;
        double horizontal = x * sinYaw + z * cosYaw;
        double y = Math.sin(latitude);
        return new Point(x * cosYaw - z * sinYaw, y * cosPitch - horizontal * sinPitch,
                y * sinPitch + horizontal * cosPitch);
    }

    record Coordinates(double longitude, double latitude) {}
    record Point(double x, double y, double depth) {}
}
