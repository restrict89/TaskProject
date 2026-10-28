import json, secrets, subprocess, tempfile, uuid, urllib.request
from pathlib import Path
root=Path.cwd()
user_id,project_id=str(uuid.uuid4()),str(uuid.uuid4())
email='task-smoke-'+user_id+'@example.com'
password=secrets.token_urlsafe(32)
jars=[]
for group,artifact in [('org.springframework.security','spring-security-crypto'),('org.springframework','spring-jcl'),('commons-logging','commons-logging')]:
 jars.extend(str(p) for p in (root/'.gradle-cache/caches/modules-2/files-2.1'/group/artifact).glob('**/*.jar'))
with tempfile.TemporaryDirectory() as tmp:
 source=Path(tmp)/'HashPassword.java'
 source.write_text('''import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
public class HashPassword { public static void main(String[] args) throws Exception {
String password = new java.io.BufferedReader(new java.io.InputStreamReader(System.in)).readLine();
System.out.print(new BCryptPasswordEncoder().encode(password)); }}''')
 hashed=subprocess.run(['java','--class-path',':'.join(jars),str(source)],input=password+'\n',text=True,capture_output=True,check=True).stdout.strip()
 assert hashed.startswith('$2')
def sql(statement):
 return subprocess.run(['docker','exec','-i','taskproject-postgres','psql','-U','task_project','-d','task_project','-At','-v','ON_ERROR_STOP=1'],input=statement,text=True,capture_output=True,check=True).stdout.strip()
sql(f"BEGIN; INSERT INTO users(id,name,email,password_hash) VALUES ('{user_id}','Task smoke user','{email}','{hashed}'); INSERT INTO projects(id,name,owner_id) VALUES ('{project_id}','Task completion smoke test','{user_id}'); COMMIT;")
base='http://localhost:8082'
def request(method,path,body=None,token=None):
 headers={'Content-Type':'application/json'}
 if token: headers['Authorization']='Bearer '+token
 req=urllib.request.Request(base+path,data=json.dumps(body).encode() if body is not None else None,headers=headers,method=method)
 with urllib.request.urlopen(req,timeout=30) as r:
  data=r.read(); return r.status,json.loads(data) if data else None
_,tokens=request('POST','/api/auth/login',{'email':email,'password':password})
token=tokens['accessToken']
status,task=request('POST',f'/api/projects/{project_id}/tasks',{'title':'Проверка завершения задачи','description':'Создана для проверки завершения через API и записи в outbox','priority':'MEDIUM'},token)
task_id=str(uuid.UUID(task['id']))
request('PUT',f'/api/tasks/{task_id}/assignee',{'userId':user_id},token)
sql(f"UPDATE tasks SET status='IN_PROGRESS', version=version+1 WHERE id='{task_id}' AND status='TODO';")
complete_status,_=request('POST',f'/api/tasks/{task_id}/complete',token=token)
_,result=request('GET',f'/api/tasks/{task_id}',token=token)
outbox=sql(f"SELECT event_type,processed_at IS NOT NULL FROM outbox_events WHERE event_type='TASK_COMPLETED' AND payload->>'taskId'='{task_id}';")
print(json.dumps({'creationHttpStatus':status,'completionHttpStatus':complete_status,'task':result,'outbox':outbox},ensure_ascii=False))
