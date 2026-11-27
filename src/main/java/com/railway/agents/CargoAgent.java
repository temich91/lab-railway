package com.railway.agents;
import com.railway.model.*;import com.railway.util.*;import com.railway.protocol.Rpc;
import jade.core.*;import jade.core.behaviours.*;import jade.domain.*;import jade.domain.FIPAAgentManagement.*;import jade.lang.acl.*;import java.util.*;
public class CargoAgent extends Agent {
 private String reportStation; private CargoConfig cargo; private boolean started=false;
 protected void setup(){reportStation=(String)getArguments()[1];cargo=(CargoConfig)getArguments()[0];addBehaviour(new TickerBehaviour(this,1000){protected void onTick(){if(started){stop();return;}ACLMessage m=new ACLMessage(ACLMessage.REQUEST);m.addReceiver(new AID(reportStation,AID.ISLOCALNAME));m.setConversationId("PLANNING_TURN");send(m);}});
 addBehaviour(new CyclicBehaviour(){public void action(){ACLMessage m=receive(MessageTemplate.and(MessageTemplate.MatchSender(new AID(reportStation,AID.ISLOCALNAME)), MessageTemplate.and(MessageTemplate.MatchConversationId("PLANNING_TURN"),MessageTemplate.MatchPerformative(ACLMessage.INFORM))));if(m==null){block();return;}started=true;try{plan();}catch(Exception e){e.printStackTrace();result("-",-1,-1,false,0,"ERROR");}doDelete();}});}
 private void plan()throws Exception{
  DFAgentDescription template=new DFAgentDescription();ServiceDescription sd=new ServiceDescription();sd.setType("railway-train");template.addServices(sd);
  Map<String,Double> quotes=new HashMap<>();String body=JsonUtils.toJson(cargo);
  ACLMessage local=Rpc.call(this,cargo.getFromStation(),"LIST_TRAINS",String.valueOf(cargo.getReadyTime()));
  Set<String> localIds=new HashSet<>();
  if(Rpc.ok(local)&&!local.getContent().isEmpty())localIds.addAll(Arrays.asList(local.getContent().split(",")));
  System.out.println("["+getLocalName()+"] Station list: "+localIds+". Requesting pickup offers including remote trains.");
  for (DFAgentDescription d : DFService.search(this, template)) {
   String id = d.getName().getLocalName();
   ACLMessage reply = Rpc.call(this, id, "QUOTE", body);
   if (!Rpc.ok(reply)) continue;
   DeliveryReport.TrainOffer offer = JsonUtils.fromJson(reply.getContent(), DeliveryReport.TrainOffer.class);
   quotes.put(id, offer.cost);
   Rpc.call(this, reportStation, "RECORD_OFFER", reply.getContent());
  }
  List<String> ids=new ArrayList<>(quotes.keySet());ids.sort(Comparator.comparingDouble((String id)->quotes.get(id)).thenComparing(id->id));
  for(String id:ids){System.out.println("["+getLocalName()+"] предложение "+id+", стоимость "+quotes.get(id));ACLMessage r=Rpc.call(this,id,"BOOK",body);if(Rpc.ok(r)){String[] p=r.getContent().split(";");int dep=Integer.parseInt(p[0]),arr=Integer.parseInt(p[1]),complete=Integer.parseInt(p[2]);result(id,dep,arr,complete<=cargo.getDeadline(),Double.parseDouble(p[3]),"DELIVERED");return;}}
  result("-",-1,-1,false,0,"NO_FEASIBLE_TRAIN");
 }
 private void result(String id,int dep,int arr,boolean onTime,double cost,String status){ACLMessage m=new ACLMessage(ACLMessage.INFORM);m.addReceiver(new AID(reportStation,AID.ISLOCALNAME));m.setConversationId("RECORD_CARGO_RESULT");m.setContent(cargo.getId()+";"+cargo.getType()+";"+cargo.getWeight()+";"+cargo.getFromStation()+";"+cargo.getToStation()+";"+id+";"+dep+";"+arr+";"+cargo.getDeadline()+";"+onTime+";"+cost+";"+status);send(m);}
}
