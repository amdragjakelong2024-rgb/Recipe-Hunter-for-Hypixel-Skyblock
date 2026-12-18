package dev.recipehunter;

import java.util.*;

/**
 * Everything the HUD shows for one goal, worded once per recompute. Drawing a
 * frame then only places finished strings: no recipe maths and no formatting in
 * the render path, which is what keeps the HUD free on frame time.
 *
 * One material is "in focus" (the one being collected right now) and gets the
 * big counter; the rest are one-line reminders, and finished ones collapse into
 * a count. That is the "next step, not a wall of parts" view.
 */
public record HudView(String goalId,String title,double overall,Focus focus,List<Line> others,int done,int hidden,String place,boolean here,String doneText,String moreText,String placeText,String idleTitle,String idleText){
 public record Focus(String id,String name,long total,double equivalent,double forgeFraction,String detail,String pace){}
 /** {@code waiting}: nothing left to collect for it, the rest is in the Forge. */
 public record Line(String id,String name,String count,double fraction,boolean waiting){}
 /** Other materials listed under the focused one before the rest collapses into "+N more". */
 public static final int MAX_OTHERS=5;

 public static HudView build(Catalog catalog,Book.Goal goal,List<MaterialProgress.Row> rows,GrindSession session,String context,long now,boolean hints){
  // Only materials that still need collecting can be "now grinding"; a row waiting on the Forge cannot.
  List<MaterialProgress.Row> open=new ArrayList<>();
  for(MaterialProgress.Row row:rows)if(!row.done()&&!row.waiting())open.add(row);
  String focusId=session.focus(goal.id,open,now);
  Focus focus=null;List<Line> others=new ArrayList<>();int done=0,hidden=0,waiting=0;
  for(MaterialProgress.Row row:rows){
   if(row.done()){done++;continue;}
   if(row.waiting())waiting++;
   if(!row.waiting()&&row.id().equals(focusId)&&focus==null){
    double rate=session.ratePerHour(goal.id,row.id(),now);
    String pace=GrindSession.rate(rate),eta=GrindSession.eta(row.remaining(),rate);
    if(!eta.isEmpty())pace+=" | "+eta+" left";
    focus=new Focus(row.id(),catalog.item(row.id()).name,row.total(),row.equivalent(),row.forgeFraction(),MaterialProgress.describe(catalog,row,goal.choices),pace);
   }else if(others.size()<MAX_OTHERS){
    String count=row.waiting()?GrindUnits.amount(Math.max(row.inForge(),row.reserved()))+(row.inForge()>0||row.forge()>0?" in Forge":" planned"):GrindUnits.amount(row.equivalent())+String.format(Locale.US," / %,d",row.total());
    others.add(new Line(row.id(),catalog.item(row.id()).name,count,row.fraction(),row.waiting()));
   }else hidden++;
  }
  String place="";boolean here=false;
  if(hints&&focus!=null){
   Locations.Place where=Locations.forItem(catalog,focus.id(),goal.choices);
   if(where!=null){place=where.name();here=where.here(context);}
  }
  String idleTitle=focus!=null?"":waiting>0?"Waiting for the Forge":"All materials ready!";
  String idleText=focus!=null?"":waiting>0?"Collect your items when they finish":"Craft it, then press Finish in /rh";
  return new HudView(goal.id,catalog.item(goal.id).name+(goal.count>1?" x"+goal.count:""),MaterialProgress.overall(rows),focus,List.copyOf(others),done,hidden,place,here,
   done>0?done+" done":"",hidden>0?"+"+hidden+" more in /rh":"",place.isEmpty()?"":(here?"\u00bb Here: ":"\u00bb Go to: ")+place,idleTitle,idleText);
 }
 public boolean complete(){return focus==null;}
}
