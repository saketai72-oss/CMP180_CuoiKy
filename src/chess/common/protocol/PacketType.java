package chess.common.protocol;

public enum PacketType {
    // Authentication & system
    LOGIN,
    LOGIN_OK,
    ERROR,
    PING,
    PONG,

    // Lobby & room management
    LIST_ROOMS,
    ROOM_LIST,
    CREATE_ROOM,
    JOIN_ROOM,
    QUICK_MATCH,
    ROOM_CREATED,
    LEAVE_ROOM,

    // Active game flow
    GAME_START,
    MOVE_REQUEST,
    GAME_STATE,
    CLOCK_SYNC,
    CHAT,
    OFFER_DRAW,
    DRAW_RESPONSE,
    RESIGN,
    GAME_OVER
}
