package service;

import chess.ChessGame;
import chess.ChessMove;
import chess.InvalidMoveException;
import dataaccess.DataAccess;
import dataaccess.DataAccessException;
import model.AuthData;
import model.GameData;
import requests.CreateGameRequest;
import requests.JoinGameRequest;
import requests.LeaveGameRequest;
import requests.ListGamesRequest;
import results.CreateGameResult;
import results.JoinGameResult;
import results.LeaveGameResult;
import results.ListGamesResult;

public class GameService {
    private final DataAccess dataAccess;

    public GameService(DataAccess dataAccess) {
        this.dataAccess = dataAccess;
    }


    public String getUsername(String authToken) throws DataAccessException {
        AuthData data = dataAccess.getAuthByToken(authToken);
        return data.getUsername();
    }

    public String getPlayerRole(String authToken, int gameID) throws DataAccessException {
        AuthData authData = dataAccess.getAuthByToken(authToken);
        if(authData == null){
            throw new ServiceException(401, "Authcode invalid");
        }

        GameData game = dataAccess.getGame(gameID);
        if(game == null){
            throw new ServiceException(404, "Game ID not found");
        }

        String username = authData.getUsername();
        if(username.equals(game.getWhiteUsername())){
            return "white";
        } else if(username.equals(game.getBlackUsername())){
            return "black";
        } else {
            return "observer";
        }
    }

    public CreateGameResult newGame(CreateGameRequest request) throws DataAccessException {
        if (request == null){
            throw new ServiceException(401, "Session provided is null");
        }
        String authToken = request.getAuthToken();
        AuthData authData = dataAccess.getAuthByToken(authToken);
        if (authData == null) {
            throw new ServiceException(401, "Session does not exist");
        }
        if (request.getGameName() == null) {
            throw new ServiceException(400, "Game name is required");
        }
        ChessGame game = new ChessGame();
        int gameID = dataAccess.addGame(request.getGameName(), game);
        return new CreateGameResult(gameID);
    }

    public ListGamesResult listGames(ListGamesRequest request) throws DataAccessException {
        if (request == null || dataAccess.getAuthByToken(request.getAuthToken()) == null) {
            throw new ServiceException(401, "Session does not exist");
        }
        return new ListGamesResult(dataAccess.listGames());
    }

    public JoinGameResult joinGame(JoinGameRequest request) throws DataAccessException {
        if (request == null) {
            throw new ServiceException(401, "Session provided is null");
        }
        AuthData authData = dataAccess.getAuthByToken(request.getAuthToken());
        if (authData == null) {
            throw new ServiceException(401, "Session does not exist");
        }
        if (request.getGameID() == null || request.getPlayerColor() == null) {
            throw new ServiceException(400, "Game ID and player color are required");
        }
        GameData game = dataAccess.getGame(request.getGameID());
        if (game == null) {
            throw new ServiceException(400, "Game does not exist");
        }
        boolean joiningWhite = request.getPlayerColor() == ChessGame.TeamColor.WHITE;
        String currentPlayer = joiningWhite ? game.getWhiteUsername() : game.getBlackUsername();
        if (currentPlayer != null) {
            throw new ServiceException(403, "Player color already taken");
        }

        String whiteUsername = game.getWhiteUsername();
        String blackUsername = game.getBlackUsername();

        if (joiningWhite) {
            whiteUsername = authData.getUsername();
        } else {
            blackUsername = authData.getUsername();
        }

        GameData updatedGame = new GameData( game.getGameID(),  game.getGameName(),  whiteUsername,  blackUsername, game.getGame());

        dataAccess.updateGame(updatedGame);
        return new JoinGameResult();
    }

    public ChessGame getGame(String authToken, int gameID) throws DataAccessException {
        if(dataAccess.getAuthByToken(authToken) == null) {
            throw new ServiceException(401, "Authcode invalid");
        }
        if(dataAccess.getGame(gameID) == null){
            throw new ServiceException(404, "Game ID not found");
        }
        // we should now know that the game exists and the user exists as well so we can give them the game

        return dataAccess.getGame(gameID).getGame();
    }

    public ChessGame makeMove(String authToken, int gameID, ChessMove move) throws DataAccessException, InvalidMoveException {
        if(dataAccess.getAuthByToken(authToken) == null) {
            throw new ServiceException(401, "Authcode invalid");
        }
        if(dataAccess.getGame(gameID) == null){
            throw new ServiceException(404, "Game ID not found");
        }
        AuthData authData = dataAccess.getAuthByToken(authToken);

        // now we can retrieve the whole game
        GameData gameData = dataAccess.getGame(gameID);
        String username = authData.getUsername();
        ChessGame.TeamColor playerColor;

        // check that this is their game or else throw them out
        if (username.equals(gameData.getWhiteUsername())) {
            playerColor = ChessGame.TeamColor.WHITE;
        } else if (username.equals(gameData.getBlackUsername())) {
            playerColor = ChessGame.TeamColor.BLACK;
        } else {
            throw new ServiceException(403, "Observers cannot make moves");
        }

        //now check that it's their turn
        ChessGame game = gameData.getGame();

        if (game.getTeamTurn() != playerColor) {
            throw new ServiceException(403, "It is not your turn");
        }

        // make sure the game isn't over
        if (game.getWinner() != null){
            throw new ServiceException(403, "Game has ended. Winner: " + game.getWinner().toString());
        }

        game.makeMove(move);

        if(game.isInCheckmate(game.getTeamTurn())){
            game.setWinner(playerColor);
        }

        if(game.isInStalemate(game.getTeamTurn())){
            // do something
            game.setWinner(ChessGame.TeamColor.STALEMATE); // this is sort of a garbage enum, but it seems like the easiest way to do this
        }

        //update the game
        dataAccess.updateGame(gameData);

        return game;
    }

    public void leave(String authToken, Integer gameID) throws DataAccessException {
        if (gameID == null) {
            throw new ServiceException(401, "Session provided is null");
        }
        AuthData authData = dataAccess.getAuthByToken(authToken);
        if (authData == null) {
            throw new ServiceException(401, "Session does not exist");
        }
        GameData game = dataAccess.getGame(gameID);
        if (game == null) {
            throw new ServiceException(400, "Game does not exist");
        }

        String username = authData.getUsername();

        if (username.equals(game.getWhiteUsername())) {
            game.setWhiteUsername(null);
        }

        if (username.equals(game.getBlackUsername())) {
            game.setBlackUsername(null);
        }

        dataAccess.updateGame(game);
    }

    public ChessGame resign(String authToken, Integer gameID) throws DataAccessException {
        if(dataAccess.getAuthByToken(authToken) == null) {
            throw new ServiceException(401, "Authcode invalid");
        }
        if(dataAccess.getGame(gameID) == null){
            throw new ServiceException(404, "Game ID not found");
        }
        AuthData authData = dataAccess.getAuthByToken(authToken);

        // now we can retrieve the whole game
        GameData gameData = dataAccess.getGame(gameID);
        String username = authData.getUsername();
        ChessGame.TeamColor playerColor;

        // check that this is their game or else throw them out
        if (username.equals(gameData.getWhiteUsername())) {
            playerColor = ChessGame.TeamColor.WHITE;
        } else if (username.equals(gameData.getBlackUsername())) {
            playerColor = ChessGame.TeamColor.BLACK;
        } else {
            throw new ServiceException(403, "Observers cannot make moves");
        }

        //now check that it's their turn
        ChessGame game = gameData.getGame();

        // make sure the game isn't over
        if (game.getWinner() != null){
            throw new ServiceException(403, "Game has ended. Winner: " + game.getWinner().toString());
        }

        if (playerColor == ChessGame.TeamColor.WHITE){
            game.setWinner(ChessGame.TeamColor.BLACK);
            game.setTeamTurn(ChessGame.TeamColor.BLACK);
        } else {
            game.setWinner(ChessGame.TeamColor.WHITE);
            game.setTeamTurn(ChessGame.TeamColor.WHITE);
        }
        //update the game
        dataAccess.updateGame(gameData);

        return game;
    }
}
