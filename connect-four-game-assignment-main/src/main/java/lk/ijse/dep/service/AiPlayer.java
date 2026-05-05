package lk.ijse.dep.service;

import java.lang.invoke.MutableCallSite;
import java.util.ArrayList;
import java.util.List;

public class AiPlayer extends Player{
    private static Board board;
    public AiPlayer(Board board){
        super(board);
        this.board = board;
    }

    private static class Node{
        private int col;
        private Node parent;
        private int visits=0;
        private int wins=0;
        private int moves=0;
        private double ucb = 0;
        private ArrayList<Node> children = new ArrayList<>();

        private Node(){}
        private Node(int col, Node parent){
            this.col=col;

            this.parent=parent;
        }
    }

    private static class MctsAlgorithm{
        Node root;
        ArrayList<Node> maxNodesOfUcb;
        boolean lastMove = false;

        MctsAlgorithm(){}
        private int bestMove() {

            root = new Node();
            for (int i = 0; i < 6; i++) {
                selection(root);
            }
            if (maxNodesOfUcb == null || maxNodesOfUcb.size() == 0) bestMove();
            int bestMove;
            do {
                bestMove = (int) (Math.random() * maxNodesOfUcb.size());
            }while (bestMove == maxNodesOfUcb.size());
            return maxNodesOfUcb.get(bestMove).col;
        }

        private void selection(Node parentNode){
            ArrayList<Node> childList = parentNode.children;
            if (childList.size() > 0) {
                for (Node child : childList) {
                    if (child.visits == 0) {
                        simulate(child);
                        return;
                    }
                }
                Node tempMaxUcbNode = childList.get(0);

                for (Node child : childList) {
                    if (child.ucb > tempMaxUcbNode.ucb) {
                        tempMaxUcbNode = child;
                    }
                }

                if (tempMaxUcbNode.children.size() == 0) expand(tempMaxUcbNode);
                else selection(tempMaxUcbNode);

            } else expand(parentNode);
        }

        private void expand(Node parentNode) {
            for (int i = 0; i < 6; i++) {
                parentNode.children.add(new Node(i, parentNode));
            }
            simulate(parentNode.children.get(0));
        }

        private void simulate(Node nonVisitedNode) {
            Board logicalBoard = AiPlayer.getState(new BoardImpl(board.getBoardUI()));

            int wins = 0;
            int moves = 0;
            Piece currentPlayer = Piece.BLUE;
            Piece winningPiece;

            boolean firstTime = true;

            while ((winningPiece = logicalBoard.findWinner().getWinningPiece()) == Piece.EMPTY  && logicalBoard.existLegalMoves()) {
                currentPlayer = (currentPlayer == Piece.GREEN) ? Piece.BLUE : Piece.GREEN;
                int randomMove;
                do{

                    if (firstTime) {
                        randomMove = nonVisitedNode.col;
                        firstTime = false;
                    } else {
                        randomMove = (int) (Math.random() * 6);
                    }
                } while(randomMove == 6 || !logicalBoard.isLegalMove(randomMove));

                logicalBoard.updateMove(randomMove, currentPlayer);
                if (currentPlayer == Piece.GREEN) moves++;
            }

            if (winningPiece == Piece.GREEN) wins = 2;
            else if (winningPiece == Piece.BLUE) {
                wins = 0;
                moves = 0;
            }
            else wins = 1;

            if (winningPiece == Piece.GREEN && moves == 1) this.lastMove = true;
            backPropagation(nonVisitedNode, wins, moves);
        }

        private void backPropagation(Node simulatedNode, int win, int moves){
            Node traverseNode=simulatedNode;
            traverseNode.wins+=win;
            traverseNode.moves+=moves;
            traverseNode.visits++;

            while (traverseNode.parent!=null){
                Node parentTraverseNode = traverseNode.parent;
                parentTraverseNode.wins+=win;
                parentTraverseNode.moves+=moves;
                parentTraverseNode.visits++;
                traverseNode = traverseNode.parent;
            }
            maxNodesOfUcb=null;
            updateNodeOfMaxUcb(root);
        }

        private void updateNodeOfMaxUcb(Node node) {
            if (node == root && node.children.size() == 0) return;

            for (Node child : node.children) {
                if (child.visits > 0) {
                    child.ucb = child.wins/(child.visits * 1.0) + Math.sqrt(2) * Math.sqrt(Math.log(child.parent.visits) /child.visits);

                    if (board.isLegalMove(child.col) && child.ucb > 0) {
                        if (maxNodesOfUcb == null || child.ucb > maxNodesOfUcb.get(0).ucb || (child.ucb == maxNodesOfUcb.get(0).ucb && child.moves < maxNodesOfUcb.get(0).moves)) {
                            maxNodesOfUcb = new ArrayList<>();
                            maxNodesOfUcb.add(child);
                        }
                        else if (child.ucb == maxNodesOfUcb.get(0).ucb&& child.moves == maxNodesOfUcb.get(0).moves) {
                            maxNodesOfUcb.add(child);
                        }
                    }
                    if (child.children.size() != 0) {
                        updateNodeOfMaxUcb(child);
                    }
                }
            }
        }

    }
    @Override
    public void movePiece(int col) {
        Board State = getState(new BoardImpl(board.getBoardUI()));
        MctsAlgorithm mctsAlgorithm = new MctsAlgorithm();

        int win = mctsAlgorithm.bestMove();
        int defend = defenceMove(State);

        if (mctsAlgorithm.lastMove == true) {
            col = win;
        } else if (defend==-1) {
            col=win;
        } else {
            col=defend;
        }

        board.updateMove(col, Piece.GREEN);
        board.getBoardUI().update(col, false);

        Winner winner = board.findWinner();
        if (winner.getWinningPiece()!=Piece.EMPTY){
            board.getBoardUI().notifyWinner(winner);
        } else if (!board.existLegalMoves()){
            board.getBoardUI().notifyWinner(new Winner(Piece.EMPTY));
        }
    }

    private int defenceMove(Board state) {

        for (int i = 0; i < Board.NUM_OF_COLS; i++) {
            int row= board.findNextAvailableSpot(i);
            if (row<3||row==-1) continue;
            int blueCount=0;
            int j = row -1;
            while (j<row-4&&state.getPiece()[i][j]==Piece.BLUE){
                blueCount++;
                j--;
            }
            if (blueCount==3) return i;
        }

        for (int i = 0; i < Board.NUM_OF_COLS; i++) {
            int row = board.findNextAvailableSpot(i);
            if (row==-1) continue;
            for (int j = i-3; j <=i ; j++) {
                if (j<0) continue;
                int blueCount=0;
                for (int k =j; k<j+4; k++){
                    if (k==i||k>=Board.NUM_OF_COLS) continue;
                    if(state.getPiece()[k][row]==Piece.BLUE) blueCount++;
                    else break;
                }
                if (blueCount==3) return i;
            }
        }
        return -1;
    }
    public static BoardImpl getState(BoardImpl logicalBoard){
        Piece[][] state=getStatePiece();
        for (int i = 0; i < Board.NUM_OF_ROWS; i++) {
            for (int j = 0; j < Board.NUM_OF_COLS; j++) {
                logicalBoard.updateMove(j,i,state[j][i]);
            }
        }
        return logicalBoard;
    }
    public static Piece[][] getStatePiece() {
        Piece[][] statePiece = new Piece[Board.NUM_OF_COLS][Board.NUM_OF_ROWS];
        Piece[][] piece = board.getPiece();

        for (int i = 0; i < Board.NUM_OF_COLS; i++) {
            for (int j = 0; j < Board.NUM_OF_ROWS; j++) {
                statePiece[i][j]=piece[i][j];
            }

        }
        return statePiece;
    }
}