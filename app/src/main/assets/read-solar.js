(function(){
  var t=document.body ? document.body.innerText.replace(/\u00a0/g,' ') : '';
  function number(labels,units) {
    var r=new RegExp('(?:'+labels+')\\s*(?:'+units+')\\s*([-+]?[0-9]+(?:[.,][0-9]+)*)','i');
    var m=t.match(r);
    if(!m) return null;
    return m[1];
  }
  var daily=number('Daily Yield|Geração diária|Geração de hoje|Produção diária','kWh');
  var monthly=number('Monthly Yield|Geração mensal|Produção mensal','kWh');
  var power=number('Power|Potência','kW');
  var total=number('Total Yield|Geração total|Produção total','(?:MWh|kWh)');
  var totalUnit=t.match(/(?:Total Yield|Geração total|Produção total)\s*(MWh|kWh)/i);
  var last=t.match(/Last Update:\s*(Within\s+\d+\s*(?:Min|Hour|Sec)[a-z]*|\d{4}-\d{2}-\d{2}[^\n]{0,32})/i);
  var cap=t.match(/([0-9]+(?:[.,][0-9]+)*)\s*kWp/i);
  if(daily===null || monthly===null || power===null) return null;
  return {power:power,day:daily,month:monthly,total:total,totalUnit:totalUnit?totalUnit[1]:'',last:last?last[1]:'',capacity:cap?cap[1]:''};
})()
