package chess.common.chess;

import java.io.Serializable;
import java.util.Objects;

public final class Piece implements Serializable {
    private static final long serialVersionUID = 1L;

    private final PieceColor color;
    private final PieceType type;

    public Piece(PieceColor color, PieceType type) {
        this.color = Objects.requireNonNull(color);
        this.type = Objects.requireNonNull(type);
    }

    public PieceColor getColor() {
        return color;
    }

    public PieceType getType() {
        return type;
    }

    public String getUnicodeSymbol() {
        return type.getSymbol(color);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Piece other)) return false;
        return color == other.color && type == other.type;
    }

    @Override
    public int hashCode() {
        return Objects.hash(color, type);
    }

    @Override
    public String toString() {
        return color.name().charAt(0) + "_" + type.name();
    }
}
