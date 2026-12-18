package dev.recipehunter;

/**
 * Hypixel sends the player from server to server (hub, island, mines) over one
 * network link, and every such move looks like a fresh "join" to the client.
 * Only a new link is a new session; treating each move as one wiped all
 * storage counts and forced the player to reopen Sacks.
 */
public final class Session {
 private Object link;
 /** @return true when this join starts a new session, false for a world change. */
 public boolean begin(Object current){
  boolean fresh=current==null||current!=link;
  link=current;
  return fresh;
 }
 public void end(){link=null;}
}
