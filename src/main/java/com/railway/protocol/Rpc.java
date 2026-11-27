package com.railway.protocol;
import jade.core.*;
import jade.lang.acl.*;
public final class Rpc {
 public static ACLMessage call(Agent a,String target,String topic,String body){
  ACLMessage m=new ACLMessage(ACLMessage.REQUEST);m.addReceiver(new AID(target,AID.ISLOCALNAME));m.setConversationId(topic);m.setReplyWith(java.util.UUID.randomUUID().toString());m.setContent(body);a.send(m);
  return a.blockingReceive(MessageTemplate.and(MessageTemplate.MatchInReplyTo(m.getReplyWith()),MessageTemplate.MatchSender(new AID(target,AID.ISLOCALNAME))),"BOOK".equals(topic)?60000:5000);
 }
 public static void reply(Agent a,ACLMessage m,boolean ok,String text){ACLMessage r=m.createReply();r.setPerformative(ok?ACLMessage.INFORM:ACLMessage.REFUSE);r.setContent(text);a.send(r);}
 public static boolean ok(ACLMessage r){return r!=null&&r.getPerformative()==ACLMessage.INFORM;}
}
