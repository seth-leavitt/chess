package server.websocket;

import chess.ChessGame;
import com.google.gson.Gson;
import service.ServiceException;
import websocket.messages.ServerMessage;

import java.io.IOException;
import java.rmi.ServerException;
import java.util.Map;
import java.util.Vector;
import java.util.concurrent.ConcurrentHashMap;

// this started as the petshop example code
/**
 * Tracks which visitor is on each connection and broadcasts notifications to them.
 * Broadcasting is best effort: a failed connection is dropped and never stops the others.
 */
public class ConnectionManager {
    private final Map<Integer, Vector<Connection>> ChessGame_connections = new ConcurrentHashMap<>();

    Gson gson = new Gson();

    public void add(int gameID, Connection connection) {
        Vector<Connection> connections = ChessGame_connections.computeIfAbsent(gameID, key -> new Vector<>()); // this is a new method for me, but suggested as a way to get around the key not existing
        connections.add(connection);
    }

    public void remove(int game, Connection connection) {

        ChessGame_connections.get(game).remove(connection);
    }

    public void broadcastGame(int game, ServerMessage notification){
        String msg = gson.toJson(notification);

        Vector<Connection> game_connections = ChessGame_connections.get(game);
        for(Connection connection : game_connections){
            try{
            connection.send(msg);}
            catch (IOException exception){
                System.out.println(connection.toString() + " is a busted connection, throwing it out...");
                ChessGame_connections.get(game).remove(connection);
            }
        }
    }

    public void exclusionaryBroadcastGame(int game, ServerMessage notification, Connection connectionToAvoid){
        String msg = gson.toJson(notification);

        Vector<Connection> game_connections = ChessGame_connections.get(game);
        for(Connection connection : game_connections){
            if (!connection.equals(connectionToAvoid)) {
                try {
                    connection.send(msg);
                }
            catch(IOException exception){
                        System.out.println(connection.toString() + " is a busted connection, throwing it out...");
                        ChessGame_connections.get(game).remove(connection);
                    }
                }
            }
        }
    }