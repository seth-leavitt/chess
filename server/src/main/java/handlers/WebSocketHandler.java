package handlers;

import chess.ChessGame;
import chess.InvalidMoveException;
import com.google.gson.Gson;
import dataaccess.DataAccessException;
import io.javalin.websocket.WsCloseContext;
import io.javalin.websocket.WsConnectContext;
import io.javalin.websocket.WsMessageContext;
import server.websocket.ConnectionManager;
import server.websocket.WebSocketConnection;
import service.GameService;
import service.ServiceException;
import websocket.commands.MakeMoveCommand;
import websocket.commands.UserGameCommand;
import websocket.messages.ErrorMessage;
import websocket.messages.LoadGameMessage;
import websocket.messages.NotificationMessage;
import websocket.messages.ServerMessage;

import java.util.Map;

public class WebSocketHandler {
    final GameService gameService;
    final ConnectionManager connectionManager = new ConnectionManager();
    Gson gson = new Gson();

    public WebSocketHandler(GameService gameService){
        this.gameService = gameService;
    }

    public void connect(WsMessageContext context ,UserGameCommand command) {
        Gson gson = new Gson();


        try {
            // first try to add the game to the connections manager
            ChessGame game = gameService.getGame(command.getAuthToken(), command.getGameID());
            String username = gameService.getUsername(command.getAuthToken());
            String role = gameService.getPlayerRole(command.getAuthToken(), command.getGameID());

            WebSocketConnection connection = new WebSocketConnection(context.session);

            connectionManager.add(command.getGameID(), connection);
            LoadGameMessage messageForClient = new LoadGameMessage(game);
            context.send(gson.toJson(messageForClient));

            //assuming everything happened without any errors we should notify everyone
            ServerMessage message = new NotificationMessage(username + " joined as " + role + ".");
            connectionManager.exclusionaryBroadcastGame(command.getGameID(), message, connection);
        } catch (ServiceException e){
            ServerMessage message = new ErrorMessage("Error with connection: " + e.toString());
            context.send(gson.toJson(message));
        } catch (DataAccessException e) {
            ServerMessage message = new ErrorMessage("Error with dataAccess: " + e.toString());
            context.send(gson.toJson(message));
        }
    }

    public void make_move(WsMessageContext context, MakeMoveCommand command) throws DataAccessException, InvalidMoveException {
        try {
            ChessGame newGame = gameService.makeMove(command.getAuthToken(), command.getGameID(), command.getMove());
            LoadGameMessage message = new LoadGameMessage(newGame);
            String username = gameService.getUsername(command.getAuthToken());
            NotificationMessage notification = new NotificationMessage(username + " made a move: " + command.getMove().toString());
            connectionManager.broadcastGame(command.getGameID(), message);

            // we need to make the connection so that we can exclude it
            WebSocketConnection connectionToAvoid = new WebSocketConnection(context.session);
            connectionManager.exclusionaryBroadcastGame(command.getGameID(), notification, connectionToAvoid);

            ChessGame.TeamColor nextPlayer = newGame.getTeamTurn();


            // do the needed broadcasts
            if (newGame.isInCheckmate(nextPlayer)) {
                NotificationMessage checkmateNotification = new NotificationMessage(nextPlayer + " is in checkmate!");
                connectionManager.broadcastGame(command.getGameID(), checkmateNotification);

            } else if (newGame.isInCheck(nextPlayer)) {
                NotificationMessage checkNotification = new NotificationMessage(nextPlayer + " is in check!");
                connectionManager.broadcastGame(command.getGameID(), checkNotification);
            } else if (newGame.isInStalemate(nextPlayer)) {
                NotificationMessage stalemateNotification = new NotificationMessage("Game ends in a stalemate.");
                connectionManager.broadcastGame(command.getGameID(), stalemateNotification);
            }

        } catch (InvalidMoveException | ServiceException exception) {
            context.send(gson.toJson( new ErrorMessage(exception.getMessage())));

        } catch (DataAccessException exception) {
            context.send(gson.toJson(new ErrorMessage("Unable to complete the move")));
        }
    }

    public void leave_game(WsMessageContext context ,UserGameCommand command) throws DataAccessException {
        try {
            String username = gameService.getUsername(command.getAuthToken());
            gameService.leave(command.getAuthToken(), command.getGameID());

            NotificationMessage leftGameMessage = new NotificationMessage(username + "has left the game");
            WebSocketConnection connectionToAvoid = new WebSocketConnection(context.session);
            connectionManager.exclusionaryBroadcastGame(command.getGameID(), leftGameMessage, connectionToAvoid);
            connectionManager.remove(command.getGameID(), connectionToAvoid);
        } catch (ServiceException exception) {
            context.send(gson.toJson( new ErrorMessage(exception.getMessage())));

        } catch (DataAccessException exception) {
            context.send(gson.toJson(new ErrorMessage("Unable to complete the move")));
        }
    }

    public void resign(WsMessageContext context ,UserGameCommand command) {
        try{
            ChessGame newGame = gameService.resign(command.getAuthToken(), command.getGameID());
            String username = gameService.getUsername(command.getAuthToken());

//            LoadGameMessage message = new LoadGameMessage(newGame);
//            connectionManager.broadcastGame(command.getGameID(), message);

            ChessGame.TeamColor nextPlayer = newGame.getTeamTurn();

            NotificationMessage stalemateNotification = new NotificationMessage(nextPlayer.name() + " wins by resignation! " + username + " Has Resigned.");
            connectionManager.broadcastGame(command.getGameID(), stalemateNotification);

        } catch (ServiceException exception) {
            context.send(gson.toJson( new ErrorMessage(exception.getMessage())));

        } catch (DataAccessException exception) {
            context.send(gson.toJson(new ErrorMessage("Unable to complete the move")));
        }
    }
}
