// 本机只读短时负载检查；用户自行取得专用演示账号 token，不写入日志。
const endpoint=process.env.TRAINLOG_TEST_URL||'http://localhost:8080/api/training/stats?days=30';
const token=process.env.TRAINLOG_TEST_TOKEN;
if(!token) throw new Error('请使用专用测试账号并在当前进程设置 TRAINLOG_TEST_TOKEN');
const url=new URL(endpoint);
if(!['localhost','127.0.0.1','[::1]'].includes(url.hostname)) throw new Error('本脚本只允许对本机服务执行');
const concurrency=10,requestsEach=15,times=[];let failures=0;
const start=performance.now();
await Promise.all(Array.from({length:concurrency},async()=>{
  for(let i=0;i<requestsEach;i++){
    const begin=performance.now();
    try{
      const response=await fetch(url,{headers:{[process.env.TRAINLOG_TEST_TOKEN_HEADER||'admin-token']:token},signal:AbortSignal.timeout(10000)});
      const body=await response.json();
      if(!response.ok||!(body.code===0||body.code===200)) failures++;
    }catch{failures++;}
    times.push(performance.now()-begin);
  }
}));
const elapsed=(performance.now()-start)/1000;
times.sort((a,b)=>a-b);
const p=q=>+(times[Math.ceil(times.length*q)-1]).toFixed(1);
console.log(JSON.stringify({concurrency,total:times.length,failures,elapsedSeconds:+elapsed.toFixed(2),requestsPerSecond:+(times.length/elapsed).toFixed(2),p50Ms:p(.5),p95Ms:p(.95),p99Ms:p(.99)},null,2));
