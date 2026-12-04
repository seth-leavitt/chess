package client;

import chess.*;
import client.webSocket.WebSocketFacade;
import com.google.gson.Gson;
import jakarta.websocket.DeploymentException;
import jakarta.websocket.Session;
import model.GameSummary;
import ui.ChessBoardRenderer;
import websocket.commands.MakeMoveCommand;
import websocket.commands.UserGameCommand;
import websocket.commands.UserLeaveCommand;
import websocket.commands.UserResignCommand;

import java.io.Console;
import java.io.IOException;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Scanner;

public class ClientMain {
    private static final ServerFacade FACADE = new ServerFacade(8080);
    private static final Scanner SCANNER = new Scanner(System.in);
    private static String authToken;
    private static List<GameSummary> games = List.of();
    private static GameSummary selectedGame = null;
    private static ChessGame currentGame = null;
    private static ChessGame.TeamColor currentColor = null;
    private static WebSocketFacade websocketFacade = null;
    private static boolean observing = false;

    public static void main(String[] args) {
        var piece = new ChessPiece(ChessGame.TeamColor.WHITE, ChessPiece.PieceType.PAWN);
        System.out.println("♕ 240 Chess Client: " + piece);
        help(false);

        while (SCANNER.hasNextLine()) {

            String line = SCANNER.nextLine().trim().toLowerCase();
            boolean loggedIn = authToken != null;

            try {
                executeCommand(line, loggedIn);
            } catch (IOException ex){
                System.out.println("Could not complete " + line + ". Check your information and make sure the server is running.");
            } catch (IllegalArgumentException ex){
                System.out.println(ex.getMessage());
            } catch (NoSuchElementException ex){
                break;
            } catch (DeploymentException ex){
                System.out.println(ex.toString());
            }
        }
    }

    private static void executeCommand(String line, boolean loggedIn) throws IOException, DeploymentException{
        if(loggedIn && (line.equals("login") || line.equals("register"))){
            System.out.println("Please log out first.");
            return;
        }
        if((!loggedIn || websocketFacade != null) && List.of("logout", "create", "list", "play", "observe").contains(line)){
            System.out.println("Please log in first.");
            return;
        }
        if(websocketFacade == null && List.of("redraw", "move", "leave", "resign", "legal").contains(line)){
            System.out.println("No active game");
            return;
        }
        if(observing && (line.equals("move") || line.equals("resign"))){
            System.out.println("Observers cannot move or resign.");
            return;
        }
        if(currentGame == null && List.of("redraw", "legal").contains(line)){
            System.out.println("The game is still loading.");
            return;
        }
        switch (line){
            case "help" -> help(loggedIn);
            case "quit" -> quit(loggedIn);
            case "login" -> login();
            case "register" -> register();
            case "logout" -> logout();
            case "create" -> createGame();
            case "list" -> listGames();
            case "play" -> playGame();
            case "observe" -> observeGame();
            case "redraw" -> drawBoard(currentGame, currentColor);
            case "move" -> makeMove();
            case "leave" -> leaveGame();
            case "resign" -> resignGame();
            case "legal" -> showLegalMoves(currentGame, currentColor);
            default -> System.out.println("Unknown command. Type help to see available commands.");
        }
    }

    private static void showLegalMoves(ChessGame game, ChessGame.TeamColor perspective) {
        int row = Integer.parseInt(prompt("Row of the piece"));
        int col = Integer.parseInt(prompt("Column of the piece"));

        ChessPosition inspectionPosition = new ChessPosition(row, col);

        ChessBoard board = game.getBoard();
        ChessBoardRenderer.drawChessBoardOptions(game, perspective, inspectionPosition);
        System.out.print("\u001b[0m");
    }

    private static void resignGame() {
        if (!Boolean.parseBoolean(prompt("Are you sure?"))){
            return;
        }

        UserResignCommand command = new UserResignCommand(authToken, selectedGame.getGameID());
        websocketFacade.sendCommand(command);
    }

    private static void leaveGame() throws IOException {
        UserLeaveCommand command = new UserLeaveCommand(authToken, selectedGame.getGameID());
        if(!websocketFacade.sendCommand(command)){
            return;
        }

        closeGame();
        System.out.println("You have left the game.");
        help(true);
    }

    private static void closeGame() throws IOException {
        websocketFacade.close();
        websocketFacade = null;
        selectedGame = null;
        currentGame = null;
        currentColor = null;
        observing = false;
    }

    private static void makeMove() {
        //first verify that it is the player's turn
//        if(currentGame.getTeamTurn() != currentColor){
//            System.out.println("It's not your turn!");
//            return;
//        }
        // this will be done by the service

        // get the move that we want to make
        int startingRow = Integer.parseInt(prompt("Starting row"));
        int startingCol = Integer.parseInt(prompt("Starting Col"));
        int endingRow = Integer.parseInt(prompt("Ending Row"));
        int endingCol = Integer.parseInt(prompt("Ending Column"));

        ChessPosition start = new ChessPosition(startingRow, startingCol);
        ChessPosition end = new ChessPosition(endingRow, endingCol);

        ChessPiece.PieceType promotionPiece = null;
        ChessPiece movingPiece = currentGame.getBoard().getPiece(start);

        if(movingPiece != null && movingPiece.getPieceType() == ChessPiece.PieceType.PAWN){
            boolean promoting = false;
            if(movingPiece.getTeamColor() == ChessGame.TeamColor.WHITE && endingRow == 8){
                promoting = true;
            } else if(movingPiece.getTeamColor() == ChessGame.TeamColor.BLACK && endingRow == 1){
                promoting = true;
            }

            if(promoting){
                String choice = prompt("Promote to (queen, rook, bishop, knight):").toLowerCase();
                if(choice.equals("queen")){
                    promotionPiece = ChessPiece.PieceType.QUEEN;
                } else if(choice.equals("rook")){
                    promotionPiece = ChessPiece.PieceType.ROOK;
                } else if(choice.equals("bishop")){
                    promotionPiece = ChessPiece.PieceType.BISHOP;
                } else if(choice.equals("knight")){
                    promotionPiece = ChessPiece.PieceType.KNIGHT;
                } else {
                    throw new IllegalArgumentException("Please choose queen, rook, bishop, or knight.");
                }
            }
        }

        ChessMove tentativeMove = new ChessMove(start, end, promotionPiece);
//
//        // here we need to validate the move and check if there's a promotion
//        if(!currentGame.validMoves(start).contains(tentativeMove)){
//            System.out.println("This is not a valid move!");
//            return;
//        }
        // I can actually do this in the service

        MakeMoveCommand command = new MakeMoveCommand(authToken, selectedGame.getGameID(), tentativeMove);
        websocketFacade.sendCommand(command);
    }

    public static void help(boolean loggedIn){
        System.out.println("Available commands:");
        if (websocketFacade != null){ // if there is a websocket, we should be in a game
            System.out.println("  help - Show available commands");
            System.out.println("  redraw - Redraw the board");
            if(!observing){
                System.out.println("  move - make a move");
            }
            System.out.println("  leave - Leave the game");
            if(!observing){
                System.out.println("  resign - Resign the game");
            }
            System.out.println("  legal - Highlight all legal moves a piece can make");
        } else if(loggedIn){
            System.out.println("  help - Show available commands");
            System.out.println("  logout - Log out and return to the login menu");
            System.out.println("  create - Create a new game by providing a game name");
            System.out.println("  list - List games and their current players");
            System.out.println("  play - Join a game using its list number and choose white or black");
            System.out.println("  observe - Watch a game using its list number");
            System.out.println("  quit - Log out and exit the program");
        } else {
            System.out.println("  help - Show available commands");
            System.out.println("  quit - Exit the program");
            System.out.println("  login - Log in with your username and password");
            System.out.println("  register - Create an account and log in");
        }
    }

    public static void quit(boolean loggedIn) throws IOException {
        if (loggedIn){
            logout();
        }
        System.exit(0);
    }

    public static void logout() throws IOException {
        FACADE.logout(authToken);
        authToken = null;
        games = List.of();
        System.out.println("You are logged out.");
        help(false);
    }

    public static void login() throws IOException {
        String username = prompt("Username:");
        String password = prompt("Password:");
        var response = FACADE.login(username, password);
        authToken = response.getAuthToken();
        System.out.println("Welcome, " + response.getUsername() + "!");
        help(true);
    }

    public static void register() throws IOException {
        String username = prompt("Username:");
        String password = prompt("Password:");
        String email = prompt("Email:");

        var response = FACADE.register(username, password, email);
        authToken = response.getAuthToken();
        System.out.println("Welcome, " + response.getUsername() + "!");
        help(true);
    }

    public static void createGame() throws IOException {
        String gameName = prompt("Game name:");
        FACADE.createGame(authToken, gameName);
        System.out.println("Created " + gameName + ". Use list to find it and play to join.");
    }

    public static void listGames() throws IOException {
        var response = FACADE.listGames(authToken);
        games = response.getGames();

        if(games.isEmpty()){
            System.out.println("There are no games yet. Use create to make one.");
        }
        for(int i = 0; i < games.size(); i++){
            var game = games.get(i);
            String white = game.getWhiteUsername() == null ? "Open" : game.getWhiteUsername();
            String black = game.getBlackUsername() == null ? "Open" : game.getBlackUsername();
            System.out.println((i + 1) + ". " + game.getGameName() + " - White: " + white + ", Black: " + black);
        }
    }

    public static void playGame() throws IOException, DeploymentException {
        var game = selectGame();
        if(game == null){
            return;
        }
        String color = prompt("Color (white or black):");
        ChessGame.TeamColor playerColor;
        if(color.equalsIgnoreCase("white")){
            playerColor = ChessGame.TeamColor.WHITE;
        } else if(color.equalsIgnoreCase("black")){
            playerColor = ChessGame.TeamColor.BLACK;
        } else {
            throw new IllegalArgumentException("Please choose white or black.");
        }
        FACADE.joinGame(authToken, playerColor, game.getGameID());
        UserGameCommand command = new UserGameCommand(UserGameCommand.CommandType.CONNECT, authToken, game.getGameID());

        //so first we need to connect to ws
        if(websocketFacade == null) {
            createWebSocket();
            // now we should be connected
        }

        selectedGame = game;
        currentColor = playerColor;
        currentGame = null; // this is going to be updated by the server once it hears that we've joined
        observing = false;

        websocketFacade.sendCommand(command);

        System.out.println("Joined " + game.getGameName() + ".");
    }

    public static void observeGame() throws IOException, DeploymentException {
        var game = selectGame();
        if(game == null){
            return;
        }
        if(websocketFacade == null){
            createWebSocket();
        }

        selectedGame = game;
        currentColor = ChessGame.TeamColor.WHITE; // this is arbitrary
        currentGame = null; // see playGame
        observing = true;

        UserGameCommand command = new UserGameCommand(UserGameCommand.CommandType.CONNECT, authToken, game.getGameID());
        if(!websocketFacade.sendCommand(command)){
            closeGame();
            return;
        }

        System.out.println("Observing " + game.getGameName() + ".");
    }

    private static GameSummary selectGame(){
        if(games.isEmpty()){
            System.out.println("Use list to see the available games first.");
            return null;
        }
        int number;
        try {
            number = Integer.parseInt(prompt("Game number from list:"));
        } catch (NumberFormatException ex){
            throw new IllegalArgumentException("Please enter a whole number from the game list.");
        }
        if(number < 1 || number > games.size()){
            throw new IllegalArgumentException("Please choose a number from the game list.");
        }
        return games.get(number - 1);
    }

    private static void drawBoard(ChessGame game, ChessGame.TeamColor perspective){
        ChessBoard board = game.getBoard();
        ChessBoardRenderer.drawChessBoard(board, perspective);
        System.out.print("\u001b[0m");
    }

    private static void drawOptions(GameSummary game, ChessGame.TeamColor perspective, ChessPosition positionToCheck){

    }

    private static void createWebSocket() throws DeploymentException, IOException {
        websocketFacade = new WebSocketFacade(8080);
    }

    public static void updateGame(ChessGame game){
        currentGame = game;
        drawBoard(game, currentColor);
    }

    private static String prompt(String message){
        System.out.println(message);
        String value = SCANNER.nextLine().trim();
        if(value.isEmpty()){
            throw new IllegalArgumentException("Please enter a value.");
        }
        return value;
    }
}
