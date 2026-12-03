"""对自己的开发数据库运行；写入测试账号与订单，不进行实际支付。Python3标准库。"""
import argparse, json, secrets, time, urllib.request, urllib.error

parser = argparse.ArgumentParser()
parser.add_argument('--base-url', default='http://127.0.0.1:1000')
args = parser.parse_args()
base = args.base_url.rstrip('/')
checks = []
def call(path, method='GET', body=None, token=None, expected='200'):
    headers = {'Content-Type': 'application/json'}
    if token: headers['token'] = token
    req = urllib.request.Request(base+path, method=method, headers=headers, data=None if body is None else json.dumps(body).encode())
    try:
        with urllib.request.urlopen(req, timeout=30) as response: result=json.load(response)
    except urllib.error.HTTPError as error:
        raise RuntimeError('HTTP请求失败：%s %s %s' % (method,path,error.code)) from error
    assert result['code']==expected, (path,result.get('code'),result.get('msg'))
    return result.get('data')

stamp=str(time.time_ns())[-12:]
password=secrets.token_urlsafe(18)
users=[call('/wx/register','POST',{'account':'team_'+role+'_'+stamp,'password':password,'nickname':'交接自检'+role}) for role in ['A','B','C']]
a,b,c=[u['token'] for u in users]
path='/member/group-orders/'+call('/member/group-orders','POST',{'shopName':'交接包测试店铺','demand':'仅自动测试，无实际付款','pickupPoint':'测试取餐点'},a)['order']['id']
call(path+'/join','POST',{},b)
call(path,token=c,expected='422')
checks.append('注册、发布、两人加入、非成员拒绝读取')
for token,name,price in [(a,'牛肉饭',30),(b,'鸡肉饭',20)]:
    call(path+'/items','POST',{'name':name,'specification':'测试口味','quantity':1,'unitPrice':price},token)
call(path+'/ready','POST',{},a)
call(path+'/items','POST',{'name':'锁单后拒绝','specification':'','quantity':1,'unitPrice':1},b,expected='422')
checks.append('个人选餐、发起人锁定、锁定后拒绝新增')
root=path+'/bill'
bill=call(root,'POST',{'expectedVersion':0,'platform':'meituan','actualAmount':44,'orderTail':'TEST','items':[{'userId':users[0]['id'],'name':'牛肉饭','amount':30},{'userId':users[1]['id'],'name':'鸡肉饭','amount':20}],'packaging':[],'discountAmount':10,'deliveryFee':4,'receivingInstructions':'自动测试，不要实际转账'},a)
assert sorted(float(s['payableAmount']) for s in bill['shares'])==[18,26]
call(root+'/confirm','POST',{'version':1},a)
call(root+'/confirm','POST',{'version':1},b)
call(root+'/complete','POST',{'version':1},a,expected='422')
checks.append('分摊26/18元、全员确认、未核对补款不能结束')
call(root+'/transfer','POST',{'version':1,'note':'测试登记，无实际支付'},b)
call(root+'/receipt','POST',{'version':1,'userId':users[1]['id'],'note':'测试核对，无实际支付'},a)
assert call(path,token=b)['order']['status']=='ORDERED'
call(root+'/complete','POST',{'version':1},b,expected='422')
call(root+'/complete','POST',{'version':1},a)
assert call(path,token=b)['order']['status']=='COMPLETED'
checks.append('补款与收款登记、等待发起人、仅发起人最终结束、成员同步查看')
print(json.dumps({'passed':len(checks),'checks':checks,'testGroupId':path.rsplit('/',1)[1],'notice':'仅创建测试记录，无实际交易；随机测试密码与token不输出'},ensure_ascii=False,indent=2))
