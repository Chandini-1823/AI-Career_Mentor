import React, { useState } from 'react'
import { createRoot } from 'react-dom/client'
import { BrowserRouter, Routes, Route, Navigate, Link, useNavigate } from 'react-router-dom'
import axios from 'axios'
import './style.css'

axios.defaults.baseURL = 'http://localhost:8080'
axios.interceptors.request.use(c => {
  const token = localStorage.getItem('token')
  if (token) c.headers.Authorization = `Bearer ${token}`
  return c
})

function Shell({children}) {
  return <div className="app"><aside><h2>CareerMentor</h2><nav>
    <Link to="/dashboard">Dashboard</Link><Link to="/resume">Resumes</Link><Link to="/roles">Target role</Link>
    <Link to="/roadmap">Roadmap</Link><Link to="/opportunities">Opportunities</Link><Link to="/interview">Interview</Link><Link to="/chat">Chatbot</Link>
  </nav></aside><main>{children}</main></div>
}

function Auth() {
  const [mode,setMode]=useState('login'), [form,setForm]=useState({email:'',password:'',fullName:'',confirmPassword:''}), [error,setError]=useState('')
  const navigate=useNavigate()
  async function submit(e){e.preventDefault();setError('')
    try{
      const url=mode==='login'?'/api/auth/login':'/api/auth/register'
      const payload=mode==='login'?{email:form.email,password:form.password}:{...form,degree:'',branch:'',graduationYear:new Date().getFullYear()}
      const {data}=await axios.post(url,payload);localStorage.setItem('token',data.token);navigate('/dashboard')
    }catch(e){setError(e.response?.data?.detail || 'Unable to authenticate')}
  }
  return <div className="auth"><form onSubmit={submit}><h1>AI Career Mentor</h1><p>Build a focused plan for your next career step.</p>
    {mode==='register'&&<input placeholder="Full name" required value={form.fullName} onChange={e=>setForm({...form,fullName:e.target.value})}/>}
    <input placeholder="Email" type="email" required value={form.email} onChange={e=>setForm({...form,email:e.target.value})}/>
    <input placeholder="Password" type="password" required value={form.password} onChange={e=>setForm({...form,password:e.target.value})}/>
    {mode==='register'&&<input placeholder="Confirm password" type="password" required value={form.confirmPassword} onChange={e=>setForm({...form,confirmPassword:e.target.value})}/>}
    {error&&<div className="error">{error}</div>}<button>{mode==='login'?'Sign in':'Create account'}</button>
    <button type="button" className="link" onClick={()=>setMode(mode==='login'?'register':'login')}>{mode==='login'?'Create an account':'Already have an account?'}</button>
  </form></div>
}

function Dashboard(){return <Shell><h1>Student dashboard</h1><div className="grid">
  <Card title="Profile" text="Keep education and contact details current."/><Card title="Resume" text="Upload PDF or DOCX to begin analysis."/>
  <Card title="Target role" text="Choose a role to map required skills."/><Card title="Roadmap" text="Track focused learning milestones."/>
</div></Shell>}
function Card({title,text}){return <section className="card"><h3>{title}</h3><p>{text}</p></section>}

function Resume(){
  const [file,setFile]=useState(null),[result,setResult]=useState(null),[error,setError]=useState('')
  async function upload(e){e.preventDefault();setError('');const fd=new FormData();fd.append('file',file);try{const {data}=await axios.post('/api/resumes/upload',fd);setResult(data)}catch(e){setError(e.response?.data?.detail||'Upload failed')}}
  return <Shell><h1>Resume upload</h1><form className="panel" onSubmit={upload}><input type="file" accept=".pdf,.docx" required onChange={e=>setFile(e.target.files[0])}/><button>Parse resume</button></form>{error&&<div className="error">{error}</div>}{result&&<div className="success">Resume {result.filename} uploaded ({result.characters} characters).</div>}</Shell>
}

function Roles(){const [roles,setRoles]=useState([]),[role,setRole]=useState('')
  React.useEffect(()=>{axios.get('/api/job-roles').then(r=>setRoles(r.data)).catch(()=>setRoles([]))},[])
  return <Shell><h1>Target role</h1><div className="panel"><select value={role} onChange={e=>setRole(e.target.value)}><option value="">Select a role</option>{roles.map(r=><option key={r.id}>{r.name}</option>)}</select>{role&&<p className="success">Selected: {role}</p>}</div></Shell>
}
function Roadmap(){return <Shell><h1>Career roadmap</h1><div className="panel">Configure your resume and target role to generate a personalized roadmap. <label><input type="checkbox"/> Fundamentals complete</label></div></Shell>}
function Opportunities(){const [items,setItems]=useState([]);React.useEffect(()=>{axios.get('/api/opportunities').then(r=>setItems(r.data)).catch(()=>setItems([]))},[]);return <Shell><h1>Opportunities</h1>{items.length?items.map(i=><Card key={i.id} title={i.title} text={`${i.company||'Admin listing'} · ${i.typeName}`}/>):<div className="panel">No admin listings yet. General opportunities can be found through reputable job-search sites; this project does not fabricate vacancies.</div>}</Shell>}
function Interview(){const [questions,setQuestions]=useState([]);async function generate(){const {data}=await axios.post('/api/interview/generate',{role:'Software Developer'});setQuestions([{question:data.questions,difficulty:'AI generated'}])}return <Shell><h1>Interview preparation</h1><button onClick={generate}>Generate questions</button>{questions.map((q,i)=><Card key={i} title={`Question ${i+1}`} text={q.question}/>)}</Shell>}
function Chat(){const [message,setMessage]=useState(''),[reply,setReply]=useState('');async function send(e){e.preventDefault();const {data}=await axios.post('/api/chat',{message});setReply(data.response)}return <Shell><h1>Career chatbot</h1><div className="panel"><form onSubmit={send}><input value={message} onChange={e=>setMessage(e.target.value)} placeholder="Ask about a career path"/><button>Send</button></form>{reply&&<p>{reply}</p>}</div></Shell>}

function Protected({children}){return localStorage.getItem('token')?children:<Navigate to="/login"/>}
createRoot(document.getElementById('root')).render(<BrowserRouter><Routes>
  <Route path="/login" element={<Auth/>}/><Route path="/dashboard" element={<Protected><Dashboard/></Protected>}/>
  <Route path="/resume" element={<Protected><Resume/></Protected>}/><Route path="/roles" element={<Protected><Roles/></Protected>}/>
  <Route path="/roadmap" element={<Protected><Roadmap/></Protected>}/><Route path="/opportunities" element={<Protected><Opportunities/></Protected>}/>
  <Route path="/interview" element={<Protected><Interview/></Protected>}/><Route path="/chat" element={<Protected><Chat/></Protected>}/>
  <Route path="*" element={<Navigate to="/dashboard"/>}/>
</Routes></BrowserRouter>)
