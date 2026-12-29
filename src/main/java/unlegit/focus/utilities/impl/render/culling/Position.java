package unlegit.focus.utilities.impl.render.culling;

public class Position {
    public double x;
    public double y;
    public double z;

    public Position() {
    }

    public Position(double x, double y, double z) {
        this.x = x;
        this.y = y;
        this.z = z;
    }

    public Position set(double x, double y, double z) {
        this.x = x;
        this.y = y;
        this.z = z;
        return this;
    }

    public void setFromOffset(Position position, double offsetX, double offsetY, double offsetZ) {
        this.x = position.x + offsetX;
        this.y = position.y + offsetY;
        this.z = position.z + offsetZ;
    }

    public Position divide(Position position) {
        this.x /= position.x;
        this.y /= position.y;
        this.z /= position.z;
        return this;
    }

    public Position normalize() {
        double length = Math.sqrt(this.x * this.x + this.y * this.y + this.z * this.z);
        this.x /= length;
        this.y /= length;
        this.z /= length;
        return this;
    }
}
