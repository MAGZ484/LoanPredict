
import json,http.server,socketserver
S={'o':None}
def res():
    p=dict(gender='Female',married='No',dependents='0',education='Graduate',selfEmployed='No',propertyArea='Urban',applicantIncome=3800.0,coApplicantIncome=0.0,loanAmount=110.0,loanAmountTerm=360,creditHistory=1,loanId=None)
    return dict(valid=True,errorMessage=None,approved=True,approvalProbability=0.72,estimatedFields=['ApplicantIncome'],analyzedProfile=p,
     closestPeerMetrics={'ApplicantIncome':4100.0,'LoanAmount':128.0,'Loan_Amount_Term':360.0},peerComparisonMessage='Matched Approved Peer: Historical Record (Normalized Distance d = 0.081 <= 0.15)',
     suggestedLoanAmount=None,suggestedLoanTerm=None,suggestionMessage=None)
class H(http.server.SimpleHTTPRequestHandler):
    def __init__(s,*a,**k): super().__init__(*a,directory='build/web',**k)
    def log_message(s,*a): pass
    def do_POST(s):
        s.rfile.read(int(s.headers.get('Content-Length',0)))
        r=res()
        if s.path=='/api/submit': S['o']=r
        if s.path=='/api/suggest':
            r=S['o']; r['suggestedLoanAmount']=135.0;r['suggestedLoanTerm']=360;r['suggestionMessage']='Historical suggestion only (not a formal loan offer): based on similar approved applicants.'
        b=json.dumps(dict(result=r,original=S['o'] or r,current=S['o'] or r)).encode()
        s.send_response(200);s.send_header('Content-Type','application/json');s.send_header('Content-Length',str(len(b)));s.end_headers();s.wfile.write(b)
socketserver.TCPServer.allow_reuse_address=True
socketserver.TCPServer(('127.0.0.1',8767),H).serve_forever()
