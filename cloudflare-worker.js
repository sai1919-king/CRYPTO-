const cors={"Access-Control-Allow-Origin":"*","Access-Control-Allow-Methods":"GET,OPTIONS"};
export default {
 async fetch(req,env){
  if(req.method==="OPTIONS")return new Response(null,{headers:cors});
  const u=new URL(req.url);
  if(u.pathname==="/health")return Response.json({ok:true,cron:"*/30 * * * *"},{headers:cors});
  if(u.pathname==="/latest"){const x=await env.CRYPTO_REPORTS.get("latest");return new Response(x||'{"status":"waiting_for_first_run"}',{headers:{...cors,"Content-Type":"application/json"}});}
  return new Response("CryptoScope AI cloud monitor",{headers:cors});
 },
 async scheduled(controller,env,ctx){ctx.waitUntil(run(env));}
};
async function run(env){
 const ids=(env.WATCHLIST||"bitcoin,ethereum,solana").split(",").map(x=>x.trim()).join(",");
 const url="https://api.coingecko.com/api/v3/coins/markets?vs_currency=inr&ids="+encodeURIComponent(ids)+"&price_change_percentage=24h%2C7d%2C30d";
 const res=await fetch(url);if(!res.ok)throw new Error("CoinGecko HTTP "+res.status);
 const coins=await res.json();let summary="AI summary unavailable. Review the market readings and historical context.";
 if(env.AI){try{const ai=await env.AI.run("@cf/meta/llama-3.1-8b-instruct",{messages:[
  {role:"system",content:"You provide educational market research only. Never recommend buying, selling or holding; never rank assets by safety or promise predictions."},
  {role:"user",content:"Summarize these crypto market readings cautiously, separating observations from uncertainty: "+JSON.stringify(coins)}
 ]});summary=ai.response||summary;}catch(e){summary+=" AI service error: "+String(e);}}
 await env.CRYPTO_REPORTS.put("latest",JSON.stringify({generated_at:new Date().toISOString(),assets:coins,educational_report:summary,disclaimer:"Historical and current data cannot guarantee future outcomes. Not financial advice."}),{expirationTtl:604800});
}
