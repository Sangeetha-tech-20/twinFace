import { useEffect, useState } from 'react'
import { BrowserRouter, NavLink, Navigate, Route, Routes, useLocation, useNavigate } from 'react-router-dom'
import {
  ArrowRight, Bell, ChevronDown, Heart, LayoutDashboard, LogOut, Menu,
  Search, ShieldCheck, Sparkles, Upload, User, Users, X, Brain, ScanFace, Settings,
} from 'lucide-react'
import './App.css'
import { loginUser, registerUser } from './services/authService'
import {
  getCharacterMatches,
  getDoubleMatches,
  getPersonalityQuestions,
  getPersonalityAnswers,
  getSavedMatches,
  savePersonalityAnswer,
  saveProfile,
  getProfile,
  getFaceConsent,
  updateFaceConsent,
} from './services/twinService'
import api from './services/api'

const demoMatches = [
  { id: 1, name: 'Aarav', role: 'Creative explorer', face: 92, character: 81, overall: 85, interests: ['Music', 'Travel', 'Photography'], color: '#bfa1ff' },
  { id: 2, name: 'Meera', role: 'Book lover', face: 87, character: 89, overall: 88, interests: ['Reading', 'Art', 'Coffee'], color: '#f0a0cf' },
  { id: 3, name: 'Kiran', role: 'Fitness enthusiast', face: 79, character: 84, overall: 82, interests: ['Fitness', 'Tech', 'Travel'], color: '#77b8ff' },
]

function Brand({ compact = false }) {
  return (
    <NavLink className="brand" to="/" aria-label="TwinSpace home">
      <span className="brand-mark"><Sparkles size={18} /></span>
      {!compact && <span>TwinSpace</span>}
    </NavLink>
  )
}

function Button({ children, variant = 'primary', className = '', ...props }) {
  return <button className={`btn btn-${variant} ${className}`} {...props}>{children}</button>
}

function Avatar({ name, color = '#9568ff', size = 56, image }) {
  return image
    ? <img className="avatar" style={{ width: size, height: size }} src={image} alt={name} />
    : <div className="avatar avatar-initial" style={{ width: size, height: size, background: `linear-gradient(135deg, ${color}, #7446e8)` }}>{name[0]}</div>
}

function Navbar() {
  const [open, setOpen] = useState(false)
  return (
    <header className="public-navbar">
      <Brand />
      <button className="menu-button" onClick={() => setOpen(!open)} aria-label="Toggle navigation">
        {open ? <X /> : <Menu />}
      </button>
      <nav className={open ? 'nav-links open' : 'nav-links'} aria-label="Main navigation">
        <a href="#how">How it works</a>
        <a href="#features">Features</a>
        <a href="#about">About</a>
        <NavLink to="/login" className="nav-login">Log in</NavLink>
        <NavLink to="/register" className="btn btn-primary nav-start">Get started</NavLink>
      </nav>
    </header>
  )
}

function LandingPage() {
  const navigate = useNavigate()
  return (
    <div className="landing">
      <Navbar />
      <main>
        <section className="hero-section">
          <div className="hero-copy">
            <div className="eyebrow"><span /> AI-powered social discovery</div>
            <h1>Find Your <span>Digital Twin.</span></h1>
            <p className="hero-description">Discover people who look like you and think like you through visual and personality similarity.</p>
            <div className="hero-actions">
              <Button onClick={() => navigate('/register')}>Discover Your Twin <ArrowRight size={18} /></Button>
              <a className="btn btn-secondary" href="#features">Explore Features</a>
            </div>
            <p className="privacy-note"><ShieldCheck size={16} /> Consent-based matching. No identity verification.</p>
          </div>
          <div className="hero-visual" aria-label="TwinSpace matching preview">
            <div className="demo-preview-label">DEMO PREVIEW</div>
            <div className="orbit orbit-one" />
            <div className="orbit orbit-two" />
            <div className="portrait portrait-left"><Avatar name="A" color="#a982ff" size={128} /></div>
            <div className="portrait portrait-right"><Avatar name="M" color="#ef9aca" size={128} /></div>
            <div className="connection"><span /><Sparkles size={20} /><span /></div>
            <div className="score-card score-face"><ScanFace size={18} /><div><small>Face match</small><strong>92%</strong></div></div>
            <div className="score-card score-character"><Brain size={18} /><div><small>Character</small><strong>85%</strong></div></div>
          </div>
        </section>

        <section className="how-section" id="how">
          <div className="section-heading"><p>HOW IT WORKS</p><h2>Four steps to meet your match</h2></div>
          <div className="steps-grid">
            {[
              ['1', 'Create Your Profile', 'Tell us a little about yourself.'],
              ['2', 'Upload Your Photo', 'Use explicit consent before processing.'],
              ['3', 'Take the Quiz', 'Explore preferences across 15 questions.'],
              ['4', 'Discover Matches', 'View visual, character and double matches.'],
            ].map(([number, title, text]) => (
              <article className="step-card" key={number}><span>{number}</span><h3>{title}</h3><p>{text}</p></article>
            ))}
          </div>
        </section>

        <section className="features-section" id="features">
          <div className="section-heading"><p>FEATURES</p><h2>Similarity, with you in control</h2></div>
          <div className="feature-grid">
            {[
              [ScanFace, 'Face Similarity', 'Compare visual resemblance using consent-based face processing.'],
              [Brain, 'Character Similarity', 'Discover preferences and shared interests through a 15-question quiz.'],
              [Sparkles, 'Double Match', 'Combine visual and personality scores using configurable weights.'],
              [Users, 'My Digital Twin', 'See the closest overall eligible match in one place.'],
              [Heart, 'Common Things', 'Explore only the hobbies and interests users choose to share.'],
              [ShieldCheck, 'Privacy Controls', 'Manage consent, visibility, photo deletion and account safety.'],
            ].map(([Icon, title, text]) => (
              <article className="feature-card" key={title}><div className="feature-icon"><Icon /></div><h3>{title}</h3><p>{text}</p></article>
            ))}
          </div>
        </section>
      </main>
      <footer className="public-footer" id="about">
        <Brand />
        <p>Looks similar. Thinks similar. Connects differently.</p>
        <div><a href="#features">Features</a><a href="#about">Privacy</a><a href="#about">Terms</a></div>
      </footer>
    </div>
  )
}

function AuthLayout({ mode }) {
  const navigate = useNavigate()
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState('')
  const [showPassword, setShowPassword] = useState(false)
  const isRegister = mode === 'register'

  async function submit(event) {
    event.preventDefault()
    const data = new FormData(event.currentTarget)
    if (isRegister && data.get('password') !== data.get('confirmPassword')) {
      setError('Passwords do not match.')
      return
    }
    setError('')
    setLoading(true)
    try {
      const response = isRegister
        ? await registerUser({
            email: data.get('email'),
            password: data.get('password'),
            displayName: data.get('name'),
            dateOfBirth: data.get('dob'),
          })
        : await loginUser({
            email: data.get('email'),
            password: data.get('password'),
          })
      localStorage.setItem('twinspace_access_token', response.accessToken)
      localStorage.setItem('twinspace_user', JSON.stringify(response.user))
      navigate('/dashboard')
    } catch (requestError) {
      setError(requestError.response?.data?.message || 'Unable to connect to the server.')
    } finally {
      setLoading(false)
    }
  }

  return (
    <div className="auth-page">
      <div className="auth-brand"><Brand /></div>
      <div className="auth-panel">
        <div className="auth-card">
          <div className="auth-heading">
            <div className="auth-icon"><Sparkles /></div>
            <h1>{isRegister ? 'Create your account' : 'Welcome back'}</h1>
            <p>{isRegister ? 'Start discovering your digital twin.' : 'Continue your TwinSpace journey.'}</p>
          </div>
          <form onSubmit={submit}>
            {isRegister && (
              <label>Full name<input name="name" required minLength={2} placeholder="Enter your full name" /></label>
            )}
            <label>Email address<input name="email" type="email" required placeholder="you@example.com" /></label>
            <label>Password
              <div className="password-wrap">
                <input name="password" type={showPassword ? 'text' : 'password'} required minLength={8} placeholder="Minimum 8 characters" />
                <button type="button" onClick={() => setShowPassword(!showPassword)}>{showPassword ? 'Hide' : 'Show'}</button>
              </div>
            </label>
            {isRegister && (
              <>
                <label>Confirm password<input name="confirmPassword" type="password" required minLength={8} placeholder="Repeat password" /></label>
                <label>Date of birth<input name="dob" type="date" required /></label>
                <label className="check-label"><input type="checkbox" required /> I confirm that I am 18 or older.</label>
                <label className="check-label"><input type="checkbox" required /> I accept the privacy policy and consent terms.</label>
              </>
            )}
            {!isRegister && <label className="check-label"><input type="checkbox" /> Remember me</label>}
            {error && <div className="form-error" role="alert">{error}</div>}
            <Button type="submit" className="auth-submit" disabled={loading}>
              {loading ? 'Please wait...' : isRegister ? 'Create account' : 'Log in'} {!loading && <ArrowRight size={18} />}
            </Button>
          </form>
          <p className="auth-switch">
            {isRegister ? 'Already have an account?' : 'New to TwinSpace?'}{' '}
            <NavLink to={isRegister ? '/login' : '/register'}>{isRegister ? 'Log in' : 'Create account'}</NavLink>
          </p>
        </div>
      </div>
      <div className="auth-visual">
        <div className="auth-orbit" />
        <div className="auth-quote">
          <span>DOUBLE MATCH</span>
          <h2>Looks similar.<br />Thinks similar.</h2>
          <p>Find a connection that goes beyond first impressions.</p>
        </div>
      </div>
    </div>
  )
}

const navItems = [
  ['/dashboard', LayoutDashboard, 'Dashboard'],
  ['/face-matches', ScanFace, 'Face Matches'],
  ['/character-matches', Brain, 'Character Matches'],
  ['/double-matches', Sparkles, 'Double Matches'],
  ['/personality-quiz', Brain, 'Personality Quiz'],
  ['/saved-matches', Heart, 'Saved Matches'],
  ['/profile', User, 'My Profile'],
  ['/settings', Settings, 'Privacy Settings'],
]

function AppLayout({ children }) {
  const [collapsed, setCollapsed] = useState(false)
  const [mobileOpen, setMobileOpen] = useState(false)
  const [notificationsOpen, setNotificationsOpen] = useState(false)
  const [search, setSearch] = useState('')
  const navigate = useNavigate()
  const location = useLocation()
  const storedUser = JSON.parse(localStorage.getItem('twinspace_user') || 'null')
  const user = storedUser ? { name: storedUser.displayName, email: storedUser.email } : { name: 'Member' }
  const isAdmin = storedUser?.role === 'ADMIN'

  function logout() {
    localStorage.removeItem('twinspace_access_token')
    localStorage.removeItem('twinspace_user')
    navigate('/login')
  }

  return (
    <div className={`app-shell ${collapsed ? 'sidebar-collapsed' : ''}`}>
      <aside className={mobileOpen ? 'sidebar open' : 'sidebar'}>
        <div className="sidebar-head"><Brand compact={collapsed} /><button className="collapse-button" onClick={() => setCollapsed(!collapsed)}><ChevronDown /></button></div>
        <nav aria-label="Dashboard navigation">
          {navItems.map(([path, Icon, label]) => (
            <NavLink key={path} to={path} onClick={() => setMobileOpen(false)} className={({ isActive }) => isActive ? 'side-link active' : 'side-link'}>
              <Icon /><span>{label}</span>
            </NavLink>
          ))}
          {isAdmin && (
            <NavLink to="/admin" onClick={() => setMobileOpen(false)} className={({ isActive }) => isActive ? 'side-link active' : 'side-link'}>
              <ShieldCheck /><span>Admin Dashboard</span>
            </NavLink>
          )}
        </nav>
        <button className="side-link logout-link" onClick={logout}><LogOut /><span>Logout</span></button>
      </aside>
      {mobileOpen && <button className="sidebar-backdrop" aria-label="Close menu" onClick={() => setMobileOpen(false)} />}
      <div className="workspace">
        <header className="topbar">
          <button className="mobile-menu" onClick={() => setMobileOpen(true)} aria-label="Open menu"><Menu /></button>
          <div className="topbar-search">
            <Search />
            <input
              aria-label="Search matches"
              placeholder="Search matches..."
              value={search}
              onChange={event => setSearch(event.target.value)}
              onKeyDown={event => {
                if (event.key === 'Enter' && search.trim()) {
                  navigate('/double-matches')
                }
              }}
            />
          </div>
          <div className="notification-wrap">
            <button className="icon-button" aria-label="Notifications" aria-expanded={notificationsOpen} onClick={() => setNotificationsOpen(!notificationsOpen)}><Bell /><span /></button>
            {notificationsOpen && (
              <div className="notification-menu" role="status">
                <strong>Notifications</strong>
                <p>You have no new notifications.</p>
              </div>
            )}
          </div>
          <NavLink to="/profile" className="topbar-user"><Avatar name={user.name} size={38} /><div><strong>{user.name}</strong><small>Member</small></div></NavLink>
        </header>
        <main className="page-content" key={location.pathname}>{children}</main>
      </div>
    </div>
  )
}

function ProtectedRoute({ children }) {
  return localStorage.getItem('twinspace_access_token') ? children : <Navigate to="/login" replace />
}

function StatCard({ icon: Icon, label, value, change }) {
  return <article className="stat-card"><div className="stat-icon"><Icon /></div><div><p>{label}</p><strong>{value}</strong>{change && <small>{change}</small>}</div></article>
}

function MatchCard({ match, type = 'double', saved = false, onSave }) {
  const navigate = useNavigate()
  const [isSaved, setIsSaved] = useState(saved)
  const sharedTraits = match.sharedTraits || []
  const differentTraits = match.differentTraits || []
  function save() {
    setIsSaved(!isSaved)
    onSave?.(match.id)
  }
  return (
    <article className="match-card">
      <div className="match-card-head">
        <Avatar name={match.name} color={match.color} size={72} />
        <span className={`match-type ${type}`}>{type === 'face' ? 'FACE' : type === 'character' ? 'CHARACTER' : 'DOUBLE'}</span>
      </div>
      <h3>{match.name}</h3><p className="match-role">{match.role}</p>
      <div className="match-score"><strong>{type === 'face' ? match.face : type === 'character' ? match.character : match.overall}%</strong><span>similarity</span></div>
      <div className="interest-tags">{match.interests.slice(0, 3).map(item => <span key={item}>{item}</span>)}</div>
      <p className="match-explanation">
        {type === 'face'
          ? 'Estimated visual resemblance'
          : type === 'character'
            ? `Shared preference categories: ${sharedTraits.join(', ') || 'None yet'}. Different preferences: ${differentTraits.join(', ') || 'None reported'}.`
            : 'Visual and character compatibility'}
      </p>
      <div className="match-actions">
        <Button variant="secondary" onClick={() => navigate('/profile')}>View profile</Button>
        <button className={isSaved ? 'save-button saved' : 'save-button'} onClick={save} aria-label={isSaved ? 'Remove saved match' : 'Save match'}><Heart fill={isSaved ? 'currentColor' : 'none'} /></button>
      </div>
      {type === 'double' && <p className="face-disclaimer">Visual scores estimate resemblance only. This is not identity verification.</p>}
    </article>
  )
}

function Dashboard() {
  const navigate = useNavigate()
  const user = JSON.parse(localStorage.getItem('twinspace_user') || 'null')
  const [characterCount, setCharacterCount] = useState(0)
  const [doubleCount, setDoubleCount] = useState(0)
  const [savedCount, setSavedCount] = useState(0)
  const [recentMatches, setRecentMatches] = useState([])

  useEffect(() => {
    if (!user?.id) return
    getCharacterMatches(user.id).then(matches => setCharacterCount(matches.length)).catch(() => setCharacterCount(0))
    getDoubleMatches(user.id).then(matches => {
      setDoubleCount(matches.length)
      setRecentMatches(matches.slice(0, 3))
    }).catch(() => setDoubleCount(0))
    getSavedMatches(user.id).then(matches => setSavedCount(matches.length)).catch(() => setSavedCount(0))
  }, [user?.id])

  return (
    <div className="dashboard-page">
      <div className="page-heading"><div><p>MONDAY, DECEMBER 14</p><h1>Welcome back!</h1></div><Button onClick={() => navigate('/face-matches')}><Sparkles size={18} /> Find matches</Button></div>
      <section className="stats-grid">
        <StatCard icon={ScanFace} label="Face matches" value="0" />
        <StatCard icon={Brain} label="Character matches" value={characterCount} />
        <StatCard icon={Sparkles} label="Double matches" value={doubleCount} />
        <StatCard icon={Heart} label="Saved matches" value={savedCount} />
      </section>
      <section className="dashboard-grid">
        <article className="panel digital-twin-panel">
          <div className="panel-heading"><div><p>MY DIGITAL TWIN</p><h2>Closest overall match</h2></div><Button variant="secondary" onClick={() => navigate('/double-matches')}>View all</Button></div>
          {recentMatches.length > 0 ? (
            <div className="twin-preview">
              <Avatar name={recentMatches[0].displayName} color="#f0a0cf" size={92} />
              <div><span className="best-match">BEST MATCH</span><h3>{recentMatches[0].displayName}</h3><p>{recentMatches[0].sharedInterests?.join(' • ') || 'TwinSpace member'}</p></div>
              <div className="overall-ring">{Math.round(recentMatches[0].overallScore)}%</div>
            </div>
          ) : (
            <div className="twin-preview"><div><h3>No digital twin yet</h3><p>Complete the quiz to calculate an overall match.</p></div></div>
          )}
        </article>
        <article className="panel completion-panel">
          <div className="panel-heading"><div><p>PROFILE</p><h2>Completion</h2></div><strong>75%</strong></div>
          <div className="completion-bar"><span /></div>
          <p>Complete your character quiz to improve match accuracy.</p>
          <Button variant="secondary" onClick={() => navigate('/character-matches')}>Continue quiz</Button>
        </article>
      </section>
      <section>
        <div className="panel-heading recent-heading"><div><p>DISCOVER</p><h2>Recent matches</h2></div></div>
        {recentMatches.length === 0 ? (
          <section className="panel upload-panel">
            <h3>No recent matches yet</h3>
            <p className="match-explanation">Complete the personality quiz to generate character matches.</p>
          </section>
        ) : (
          <div className="match-grid">
            {recentMatches.map(match => (
              <MatchCard
                key={match.matchedUserId}
                match={{
                  id: match.matchedUserId,
                  name: match.displayName,
                  role: 'TwinSpace member',
                  face: match.faceScore,
                  character: match.characterScore,
                  overall: match.overallScore,
                  interests: match.sharedInterests || [],
                  color: '#9568ff',
                }}
              />
            ))}
          </div>
        )}
      </section>
    </div>
  )
}

function MatchPage({ type }) {
  const isFace = type === 'face'
  const isCharacter = type === 'character'
  const title = isFace ? 'Find Your Look-Alike' : isCharacter ? 'Discover Your Character Match' : 'Your Double Match'
  const [saved, setSaved] = useState(() => JSON.parse(localStorage.getItem('twinspace_saved') || '[]'))
  const [apiMatches, setApiMatches] = useState([])
  const [matchError, setMatchError] = useState('')
  const [photoPreview, setPhotoPreview] = useState('')
  const [hasConsent, setHasConsent] = useState(false)
  const user = JSON.parse(localStorage.getItem('twinspace_user') || 'null')
  useEffect(() => {
    if (!user?.id || isFace) return
    const loader = isCharacter ? getCharacterMatches : getDoubleMatches
    loader(user.id)
      .then(setApiMatches)
      .catch(() => setMatchError('Unable to load matching results.'))
  }, [isFace, isCharacter, user?.id])
  function toggleSave(id) {
    setSaved(current => {
      const next = current.includes(id) ? current.filter(item => item !== id) : [...current, id]
      localStorage.setItem('twinspace_saved', JSON.stringify(next))
      return next
    })
  }
  return (
    <div className="match-page">
      <div className="page-heading"><div><p>DEMO MATCHES</p><h1>{title}</h1></div></div>
      {isFace && (
        <article className="upload-panel">
          <div className="upload-zone">
            {photoPreview
              ? <img src={photoPreview} alt="Selected face preview" className="photo-preview" />
              : <><Upload /><h3>Upload a clear, front-facing photo</h3><p>JPEG or PNG • Maximum 10 MB • One person in the image</p></>}
            <label className="btn btn-secondary upload-label">
              Choose photo
              <input
                type="file"
                accept="image/jpeg,image/png,image/webp"
                onChange={event => setPhotoPreview(event.target.files?.[0] ? URL.createObjectURL(event.target.files[0]) : '')}
              />
            </label>
          </div>
          <label className="check-label consent-check"><input type="checkbox" checked={hasConsent} onChange={event => setHasConsent(event.target.checked)} /> I consent to temporary face processing for similarity matching.</label>
          <Button
            type="button"
            disabled={!photoPreview || !hasConsent}
            onClick={() => setMatchError('Face processing will start after the FastAPI integration is available.')}
          >
            Find My Look-Alike
          </Button>
          <p className="face-disclaimer">Face matching estimates visual resemblance only. It does not identify a person or prove a relationship.</p>
        </article>
      )}
      {matchError && <div className="form-error" role="alert">{matchError}</div>}
      <div className="match-grid">
        {(isFace ? demoMatches : apiMatches.map(match => ({
          id: match.matchedUserId,
          name: match.displayName,
          role: 'TwinSpace member',
          face: match.faceScore ?? null,
          character: match.characterScore,
          overall: match.overallScore ?? match.characterScore,
          interests: match.sharedInterests || [],
          sharedTraits: match.sharedTraits || [],
          differentTraits: match.differentTraits || [],
          color: '#9568ff',
        }))).map(match => (
          <MatchCard key={match.id} match={match} type={type} saved={saved.includes(match.id)} onSave={toggleSave} />
        ))}
      </div>
    </div>
  )
}

const emptyProfile = {
  dateOfBirth: '',
  bio: '',
  hobbies: '',
  interests: '',
  visibility: 'PRIVATE',
}

const visibilityLabels = {
  PRIVATE: 'Private',
  FRIENDS: 'Friends only (not active yet)',
  ELIGIBLE: 'All eligible users',
}

function getProfileForm(profile) {
  return {
    dateOfBirth: profile?.dateOfBirth || '',
    bio: profile?.bio || '',
    hobbies: profile?.hobbies || '',
    interests: profile?.interests || '',
    visibility: profile?.visibility || 'PRIVATE',
  }
}

function ProfilePage() {
  const [editing, setEditing] = useState(false)
  const storedUser = JSON.parse(localStorage.getItem('twinspace_user') || 'null')
  const hasUserId = Boolean(storedUser?.id)
  const user = storedUser
    ? { name: storedUser.displayName || 'Member', email: storedUser.email || '' }
    : { name: 'Member', email: '' }
  const [profile, setProfile] = useState(null)
  const [form, setForm] = useState(emptyProfile)
  const [loading, setLoading] = useState(hasUserId)
  const [saving, setSaving] = useState(false)
  const [profileError, setProfileError] = useState(hasUserId ? '' : 'Unable to identify the signed-in user.')

  useEffect(() => {
    let active = true
    if (!hasUserId) return () => { active = false }
    getProfile(storedUser.id)
      .then(saved => {
        if (!active) return
        setProfile(saved)
        setForm(getProfileForm(saved))
      })
      .catch(error => {
        if (!active) return
        if (error.response?.status === 404) {
          setProfile(null)
          setForm(emptyProfile)
          return
        }
        setProfileError(error.response?.data?.message || 'Unable to load your profile.')
      })
      .finally(() => {
        if (active) setLoading(false)
      })

    return () => { active = false }
  }, [storedUser?.id, hasUserId])

  function cancelEditing() {
    setForm(getProfileForm(profile))
    setProfileError('')
    setEditing(false)
  }

  async function saveChanges(event) {
    event.preventDefault()
    if (!storedUser?.id) {
      setProfileError('Unable to identify the signed-in user.')
      return
    }
    setSaving(true)
    setProfileError('')
    try {
      const saved = await saveProfile(storedUser.id, form)
      setProfile(saved)
      setForm(getProfileForm(saved))
      setEditing(false)
    } catch (error) {
      setProfileError(error.response?.data?.message || 'Unable to save profile.')
    } finally {
      setSaving(false)
    }
  }

  return (
    <div className="profile-page">
      <div className="page-heading">
        <div><p>MY ACCOUNT</p><h1>Profile</h1></div>
        <Button
          variant="secondary"
          disabled={loading || saving}
          onClick={() => editing ? cancelEditing() : setEditing(true)}
        >
          {editing ? 'Cancel' : profile ? 'Edit profile' : 'Create profile'}
        </Button>
      </div>
      <section className="profile-layout" aria-busy={loading}>
        <article className="profile-summary panel">
          <Avatar name={user.name} size={112} color="#9568ff" />
          <h2>{user.name}</h2><p>{user.email}</p>
          <div className="profile-status"><ShieldCheck /> Profile visibility: {visibilityLabels[profile?.visibility || form.visibility]}</div>
        </article>
        <article className="profile-details panel">
          <h2>Personal details</h2>
          {loading && <p role="status">Loading profile...</p>}
          {!loading && !profile && !profileError && <p role="status">Create your profile to save your personal details.</p>}
          {profileError && <div className="form-error" role="alert">{profileError}</div>}
          <form onSubmit={saveChanges}>
            <div className="detail-grid">
              <label>Full name<input value={user.name} disabled /></label>
              <label>Date of birth<input name="dateOfBirth" type="date" value={form.dateOfBirth} onChange={event => setForm({ ...form, dateOfBirth: event.target.value })} disabled={!editing || saving} required /></label>
              <label className="full">Short bio<textarea name="bio" maxLength={500} value={form.bio} onChange={event => setForm({ ...form, bio: event.target.value })} disabled={!editing || saving} /></label>
              <label>Hobbies<input name="hobbies" maxLength={500} value={form.hobbies} onChange={event => setForm({ ...form, hobbies: event.target.value })} disabled={!editing || saving} /></label>
              <label>Interests<input name="interests" maxLength={500} value={form.interests} onChange={event => setForm({ ...form, interests: event.target.value })} disabled={!editing || saving} /></label>
              <label>Profile visibility
                <select name="visibility" value={form.visibility} onChange={event => setForm({ ...form, visibility: event.target.value })} disabled={!editing || saving}>
                  <option value="PRIVATE">Private</option>
                  <option value="FRIENDS">Friends only (not active yet)</option>
                  <option value="ELIGIBLE">All eligible users</option>
                </select>
              </label>
            </div>
            {editing && <Button type="submit" disabled={saving}>{saving ? 'Saving...' : 'Save changes'}</Button>}
          </form>
        </article>
      </section>
    </div>
  )
}

function SettingsPage() {
  const storedUser = JSON.parse(localStorage.getItem('twinspace_user') || 'null')
  const hasUserId = Boolean(storedUser?.id)
  const [consent, setConsent] = useState(false)
  const [consentLoading, setConsentLoading] = useState(hasUserId)
  const [consentSaving, setConsentSaving] = useState(false)
  const [consentError, setConsentError] = useState(hasUserId ? '' : 'Unable to identify the signed-in user.')
  const [profile, setProfile] = useState(null)
  const [visibility, setVisibility] = useState('PRIVATE')
  const [profileLoading, setProfileLoading] = useState(hasUserId)
  const [visibilitySaving, setVisibilitySaving] = useState(false)
  const [profileError, setProfileError] = useState(hasUserId ? '' : 'Unable to identify the signed-in user.')
  const consentVersion = 'v1'

  useEffect(() => {
    let active = true
    if (!hasUserId) return () => { active = false }

    getFaceConsent(storedUser.id)
      .then(result => {
        if (active) setConsent(result.granted)
      })
      .catch(error => {
        if (active) setConsentError(error.response?.data?.message || 'Unable to load face consent.')
      })
      .finally(() => {
        if (active) setConsentLoading(false)
      })

    getProfile(storedUser.id)
      .then(result => {
        if (!active) return
        setProfile(result)
        setVisibility(result.visibility)
      })
      .catch(error => {
        if (!active) return
        if (error.response?.status === 404) {
          setProfile(null)
          setVisibility('PRIVATE')
          return
        }
        setProfileError(error.response?.data?.message || 'Unable to load profile visibility.')
      })
      .finally(() => {
        if (active) setProfileLoading(false)
      })

    return () => { active = false }
  }, [storedUser?.id, hasUserId])

  async function changeConsent(event) {
    if (!storedUser?.id) return
    setConsentSaving(true)
    setConsentError('')
    try {
      const result = await updateFaceConsent(storedUser.id, event.target.checked, consentVersion)
      setConsent(result.granted)
    } catch (error) {
      setConsentError(error.response?.data?.message || 'Unable to update face consent.')
    } finally {
      setConsentSaving(false)
    }
  }

  async function saveVisibility() {
    if (!storedUser?.id || !profile) return
    setVisibilitySaving(true)
    setProfileError('')
    try {
      const updated = await saveProfile(storedUser.id, {
        dateOfBirth: profile.dateOfBirth,
        bio: profile.bio,
        hobbies: profile.hobbies,
        interests: profile.interests,
        visibility,
      })
      setProfile(updated)
      setVisibility(updated.visibility)
    } catch (error) {
      setProfileError(error.response?.data?.message || 'Unable to update profile visibility.')
    } finally {
      setVisibilitySaving(false)
    }
  }

  return (
    <div className="settings-page">
      <div className="page-heading"><div><p>ACCOUNT SAFETY</p><h1>Privacy Settings</h1></div></div>
      <div className="settings-layout">
        <section className="settings-section panel">
          <h2><ShieldCheck /> Face privacy</h2>
          <label className="toggle-row">
            <div><strong>Face matching consent</strong><p>Face processing is not connected yet. This setting records your preference; no photo is uploaded or analyzed.</p></div>
            <input type="checkbox" aria-label="Face matching consent" checked={consent} disabled={consentLoading || consentSaving} onChange={changeConsent} />
          </label>
          {consentLoading && <p role="status">Loading consent...</p>}
          {consentError && <div className="form-error" role="alert">{consentError}</div>}
          <p>Consent record version: {consentVersion}</p>
        </section>
        <section className="settings-section panel">
          <h2><User /> Visibility</h2>
          <label>Profile visibility
            <select aria-label="Profile visibility" value={visibility} disabled={profileLoading || !profile || visibilitySaving} onChange={event => setVisibility(event.target.value)}>
              <option value="FRIENDS">Friends only (not active yet)</option>
              <option value="ELIGIBLE">All eligible users</option>
              <option value="PRIVATE">Private</option>
            </select>
          </label>
          {profileLoading && <p role="status">Loading visibility...</p>}
          {!profileLoading && !profile && <p>Create a profile before changing its visibility.</p>}
          <p>Friends-only discovery is not active until friend connections are implemented; those profiles stay out of recommendations.</p>
          {profileError && <div className="form-error" role="alert">{profileError}</div>}
          <Button variant="secondary" disabled={!profile || profileLoading || visibilitySaving || visibility === profile?.visibility} onClick={saveVisibility}>
            {visibilitySaving ? 'Saving...' : 'Save visibility'}
          </Button>
        </section>
        <section className="settings-section panel">
          <h2><Settings /> Data &amp; account</h2>
          <h3>Photos and face data</h3>
          <p>Photo upload, storage, and deletion are not connected yet. Choosing a photo on the match page only shows a local preview.</p>
          <h3>Account controls</h3>
          <p>Password changes and account deletion are not available yet.</p>
        </section>
      </div>
    </div>
  )
}

function PersonalityQuizPage() {
  const user = JSON.parse(localStorage.getItem('twinspace_user') || 'null')
  const [questions, setQuestions] = useState([])
  const [index, setIndex] = useState(0)
  const [answers, setAnswers] = useState({})
  const [loading, setLoading] = useState(Boolean(user?.id))
  const [loadError, setLoadError] = useState('')
  const [saveError, setSaveError] = useState('')
  const [complete, setComplete] = useState(false)
  const hasUserId = Boolean(user?.id)
  const displayedLoadError = hasUserId ? loadError : 'Unable to identify the signed-in user.'

  useEffect(() => {
    let active = true
    if (!hasUserId) return () => { active = false }

    Promise.all([getPersonalityQuestions(), getPersonalityAnswers(user.id)])
      .then(([loadedQuestions, savedAnswers]) => {
        if (!active) return
        const answerMap = Object.fromEntries(
          savedAnswers.map(answer => [answer.questionId, answer.selectedOption]),
        )
        setQuestions(loadedQuestions)
        setAnswers(answerMap)
        const firstUnanswered = loadedQuestions.findIndex(question => !answerMap[question.id])
        setComplete(loadedQuestions.length > 0 && firstUnanswered === -1)
        setIndex(firstUnanswered === -1 ? 0 : firstUnanswered)
      })
      .catch(() => {
        if (active) setLoadError('Unable to load personality questions or saved answers.')
      })
      .finally(() => {
        if (active) setLoading(false)
      })

    return () => { active = false }
  }, [user?.id, hasUserId])

  async function saveAndContinue() {
    if (!user || !questions[index]) return
    const question = questions[index]
    const selectedOption = answers[question.id]
    if (!selectedOption) return
    const options = JSON.parse(question.optionsJson || '[]')
    const optionIndex = options.indexOf(selectedOption)
    const score = options.length > 1 ? ((optionIndex + 1) / options.length) * 100 : 100
    setSaveError('')
    try {
      await savePersonalityAnswer(user.id, {
        questionId: question.id,
        selectedOption,
        score: Number(score.toFixed(2)),
      })
      if (index === questions.length - 1) {
        setComplete(true)
      } else {
        setIndex(index + 1)
      }
    } catch {
      setSaveError('Unable to save this answer. Your selection is still here; try again.')
    }
  }

  if (displayedLoadError) return <div className="form-error" role="alert">{displayedLoadError}</div>
  if (loading) return <div className="panel upload-panel">Loading questionnaire...</div>
  if (complete) {
    return (
      <div className="profile-page">
        <div className="page-heading"><div><p>PERSONALITY QUIZ</p><h1>Questionnaire complete</h1></div></div>
        <section className="panel upload-panel">
          <h2>Your character profile is ready</h2>
          <p className="match-explanation">Your answers are saved. Character matching uses the weighted similarity stored in TwinSpace.</p>
          <Button variant="secondary" onClick={() => { setIndex(0); setComplete(false) }}>Review answers</Button>
        </section>
      </div>
    )
  }
  const question = questions[index]
  if (!question) return <div className="panel upload-panel">No active questions are available.</div>
  const options = JSON.parse(question.optionsJson || '[]')
  const answeredCount = questions.filter(item => answers[item.id]).length

  return (
    <div className="match-page">
      <div className="page-heading"><div><p>PERSONALITY QUIZ</p><h1>Discover Your Character Match</h1></div></div>
      <section className="panel upload-panel">
        <div
          className="completion-bar"
          role="progressbar"
          aria-label="Quiz progress"
          aria-valuemin={0}
          aria-valuemax={questions.length}
          aria-valuenow={answeredCount}
        >
          <span style={{ width: `${(answeredCount / questions.length) * 100}%` }} />
        </div>
        <p className="match-explanation">Question {index + 1} of {questions.length}</p>
        <h2>{question.questionText}</h2>
        <div className="feature-grid">
          {options.map(option => (
            <button
              type="button"
              key={option}
              className={answers[question.id] === option ? 'feature-card btn-selected' : 'feature-card'}
              onClick={() => setAnswers(current => ({ ...current, [question.id]: option }))}
            >
              {option}
            </button>
          ))}
        </div>
        {saveError && <div className="form-error" role="alert">{saveError}</div>}
        <div className="match-actions">
          <Button variant="secondary" disabled={index === 0} onClick={() => setIndex(index - 1)}>Previous</Button>
          <Button disabled={!answers[question.id]} onClick={saveAndContinue}>
            {index === questions.length - 1 ? 'Submit' : 'Next'}
          </Button>
        </div>
      </section>
    </div>
  )
}

function SavedMatchesPage() {
  const [matches, setMatches] = useState([])
  const [error, setError] = useState('')
  const user = JSON.parse(localStorage.getItem('twinspace_user') || 'null')

  useEffect(() => {
    if (user?.id) {
      getSavedMatches(user.id).then(setMatches).catch(() => setError('Unable to load saved matches.'))
    }
  }, [user?.id])

  return (
    <div className="match-page">
      <div className="page-heading"><div><p>SAVED PROFILES</p><h1>Saved Matches</h1></div></div>
      {error && <div className="form-error" role="alert">{error}</div>}
      {!error && matches.length === 0 && (
        <section className="panel upload-panel">
          <h2>No saved matches yet</h2>
          <p className="match-explanation">Profiles you save will appear here.</p>
        </section>
      )}
      <div className="match-grid">
        {matches.map(saved => (
          <MatchCard
            key={saved.id}
            match={{
              id: saved.match.matchedUserId,
              name: `User ${saved.match.matchedUserId}`,
              role: 'TwinSpace member',
              face: saved.match.faceScore,
              character: saved.match.characterScore,
              overall: saved.match.overallScore,
              interests: [],
              color: '#9568ff',
            }}
            saved
          />
        ))}
      </div>
    </div>
  )
}

function AdminPage() {
  const [users, setUsers] = useState([])
  const [error, setError] = useState('')
  useEffect(() => {
    api.get('/api/users')
      .then(response => setUsers(response.data))
      .catch(() => setError('Unable to load admin overview.'))
  }, [])
  return (
    <div className="dashboard-page">
      <div className="page-heading"><div><p>ADMINISTRATION</p><h1>Admin Dashboard</h1></div></div>
      {error && <div className="form-error" role="alert">{error}</div>}
      <section className="stats-grid">
        <StatCard icon={Users} label="Users" value={users.length} />
        <StatCard icon={ShieldCheck} label="Active users" value={users.filter(user => user.status === 'ACTIVE').length} />
      </section>
      <section className="panel upload-panel">
        <h2>User overview</h2>
        {users.map(user => (
          <p key={user.id}>{user.displayName} — {user.email} — {user.status}</p>
        ))}
      </section>
    </div>
  )
}

function NotFound() {
  return <div className="not-found"><h1>404</h1><p>This page could not be found.</p><NavLink className="btn btn-primary" to="/">Go home</NavLink></div>
}

function AdminProtectedRoute({ children }) {
  const user = JSON.parse(localStorage.getItem('twinspace_user') || 'null')
  return user?.role === 'ADMIN' ? children : <Navigate to="/dashboard" replace />
}

function App() {
  useEffect(() => {
    document.title = 'TwinSpace — Find Your Digital Twin'
  }, [])
  return (
    <BrowserRouter>
      <Routes>
        <Route path="/" element={<LandingPage />} />
        <Route path="/login" element={<AuthLayout mode="login" />} />
        <Route path="/register" element={<AuthLayout mode="register" />} />
        <Route path="/dashboard" element={<ProtectedRoute><AppLayout><Dashboard /></AppLayout></ProtectedRoute>} />
        <Route path="/face-matches" element={<ProtectedRoute><AppLayout><MatchPage type="face" /></AppLayout></ProtectedRoute>} />
        <Route path="/character-matches" element={<ProtectedRoute><AppLayout><MatchPage type="character" /></AppLayout></ProtectedRoute>} />
        <Route path="/double-matches" element={<ProtectedRoute><AppLayout><MatchPage type="double" /></AppLayout></ProtectedRoute>} />
        <Route path="/personality-quiz" element={<ProtectedRoute><AppLayout><PersonalityQuizPage /></AppLayout></ProtectedRoute>} />
        <Route path="/saved-matches" element={<ProtectedRoute><AppLayout><SavedMatchesPage /></AppLayout></ProtectedRoute>} />
        <Route path="/admin" element={<ProtectedRoute><AdminProtectedRoute><AppLayout><AdminPage /></AppLayout></AdminProtectedRoute></ProtectedRoute>} />
        <Route path="/profile" element={<ProtectedRoute><AppLayout><ProfilePage /></AppLayout></ProtectedRoute>} />
        <Route path="/settings" element={<ProtectedRoute><AppLayout><SettingsPage /></AppLayout></ProtectedRoute>} />
        <Route path="*" element={<NotFound />} />
      </Routes>
    </BrowserRouter>
  )
}

export default App
