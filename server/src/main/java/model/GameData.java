package model;

import chess.ChessGame;

public class GameData {
    private final int gameID;
    private final String gameName;
    private String whiteUsername;
    private  String blackUsername;
    private final ChessGame game;

    public GameData(int gameID, String gameName, String whiteUsername, String blackUsername, ChessGame game) {
        this.gameID = gameID;
        this.gameName = gameName;
        this.whiteUsername = whiteUsername;
        this.blackUsername = blackUsername;
        this.game = game;
    }

    public int getGameID() {
        return gameID;
    }

    public String getGameName() {
        return gameName;
    }

    public String getWhiteUsername() {
        return whiteUsername;
    }

    public String getBlackUsername() {
        return blackUsername;
    }

    public ChessGame getGame() {
        return game;
    }

    public void setWhiteUsername(String o) {
        this.whiteUsername = o;
    }

    public void setBlackUsername(String o) {
        this.blackUsername = o;
    }
}
