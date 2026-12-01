package handlers;

import chess.ChessGame;
import com.google.gson.Gson;
import dataaccess.DataAccessException;
import io.javalin.websocket.WsCloseContext;
import io.javalin.websocket.WsConnectContext;
import io.javalin.websocket.WsMessageContext;
import service.GameService;
import service.ServiceException;
import websocket.commands.UserGameCommand;
import websocket.messages.LoadGameMessage;

import java.util.Map;

public class WebSocketHandler {
    final GameService gameService;

    public WebSocketHandler(GameService gameService){
        this.gameService = gameService;
    }

    public void connect(WsMessageContext context ,UserGameCommand command) {
        Gson gson = new Gson();

        try {
            ChessGame game = gameService.getGame(command.getAuthToken(), command.getGameID());
            LoadGameMessage messageForClient = new LoadGameMessage(game);
            context.send(gson.toJson(messageForClient));
        } catch (ServiceException e){
            context.send(gson.toJson(Map.of("serverMessageType", "Error",
                    "message", "Error while trying to connect: " + e.toString())));
        } catch (DataAccessException e) {
            context.send(gson.toJson(Map.of("serverMessageType", "Error",
                    "message", "Error while trying to fetch game from database: " + e.toString())));
        }
    }

    public void make_move(WsMessageContext context ,UserGameCommand command) {
    }

    public void leave_game(WsMessageContext context ,UserGameCommand command) {
    }

    public void resign(WsMessageContext context ,UserGameCommand command) {
    }
}