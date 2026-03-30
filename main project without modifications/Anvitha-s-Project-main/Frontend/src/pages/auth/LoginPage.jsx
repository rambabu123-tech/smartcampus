import React, { useState, useEffect } from 'react';
import { motion } from 'framer-motion';
import { LogIn, User, Shield, GraduationCap, Laptop, Lock } from 'lucide-react';
import { useAuth } from '../../services/AuthContext';
import { useTheme } from '../../services/ThemeContext';
import { Link, useNavigate } from 'react-router-dom';

import { initializeApp } from "firebase/app";
import { getDatabase, ref, onValue } from "firebase/database";


// Firebase configuration
const firebaseConfig = {
    databaseURL: "https://mycampus-smart-dashboard-default-rtdb.firebaseio.com/"
};

// Initialize Firebase
const app = initializeApp(firebaseConfig);
const database = getDatabase(app);

const LoginPage = () => {

    const [role, setRole] = useState('STUDENT');
    const [username, setUsername] = useState('');
    const [password, setPassword] = useState('');
    const [loading, setLoading] = useState(false);

    // Debug username state changes
    useEffect(() => {
        console.log('🔍 Username state changed:', username);
    }, [username]);

    const { login } = useAuth();
    const { theme } = useTheme();
    const navigate = useNavigate();


    // 🔥 Fetch UID from Firebase
    useEffect(() => {
        console.log('🔥 Firebase UID Fetch Start');
        
        const uidRef = ref(database, "RFID/UID");
        console.log('🔥 Firebase reference created:', uidRef);

        onValue(uidRef, (snapshot) => {
            console.log('🔥 Firebase snapshot received:', snapshot);
            console.log('🔥 Firebase snapshot exists:', snapshot.exists());
            
            const data = snapshot.val();
            console.log('🔥 Raw Firebase data:', data);
            console.log('🔥 Data type:', typeof data);
            console.log('🔥 Data length:', data ? data.length : 'N/A');

            if (data) {
                console.log('🔥 Setting username to Firebase data:', data);
                setUsername(data); // Auto fill Identity Key
                console.log('🔥 Username state after setting:', data);
            } else {
                console.log('🔥 No data found in Firebase at RFID/UID');
            }
        }, (error) => {
            console.error('🔥 Firebase error:', error);
        });

    }, []);


    const handleLogin = async (e) => {

        e.preventDefault();

        if (role === 'ADMIN') {

            if (username === 'admin' && password === 'admin') {

                login(role, { name: 'System Administrator', id: 'ADMIN_001', role: 'ADMIN' });

                navigate('/');

            } else {

                alert('CRITICAL ERROR: Invalid Administrative Credentials');

            }

            return;

        }

        if (!username || !password) return alert('Please input identity and token');

        setLoading(true);

        try {

            await login(role, { username, password });

            navigate('/');

        } catch (error) {

            alert(error.message);

        } finally {

            setLoading(false);

        }

    };


    const roles = [
        { id: 'STUDENT', label: 'Student', icon: GraduationCap },
        { id: 'TEACHER', label: 'Teacher', icon: Laptop },
        { id: 'ADMIN', label: 'Admin', icon: Shield },
    ];


    return (

        <div className="min-h-screen w-full flex items-center justify-center p-6 relative overflow-hidden bg-[var(--bg-primary)]">

            <div className="absolute top-[-20%] left-[-10%] w-[60%] h-[60%] bg-[var(--accent-primary)]/10 blur-[150px] rounded-full" />
            <div className="absolute bottom-[-20%] right-[-10%] w-[60%] h-[60%] bg-[var(--accent-primary)]/5 blur-[150px] rounded-full" />

            <motion.div
                initial={{ scale: 0.9, opacity: 0 }}
                animate={{ scale: 1, opacity: 1 }}
                className="w-full max-w-md glass-card-accent p-10 z-10 border-[var(--border-primary)]"
            >

                <div className="text-center mb-8">

                    <div className="w-20 h-20 bg-white rounded-2xl flex items-center justify-center mx-auto mb-4 shadow-xl shadow-[var(--accent-primary)]/10 border border-white/10 overflow-hidden">

                        <img src="/logo.jpeg" alt="Logo" className="w-full h-full object-cover" />

                    </div>

                    <h1 className="text-3xl font-black text-[var(--text-primary)] tracking-tight uppercase">
                        Avanthi Institute
                    </h1>

                    <p className="text-[10px] font-black uppercase tracking-[0.4em] mt-1 text-[var(--accent-primary)]">
                        Engineering & Technology
                    </p>

                </div>


                <form onSubmit={handleLogin} className="space-y-6">

                    <div className="space-y-2">

                        <label className="text-[10px] font-black text-[var(--text-secondary)] uppercase tracking-[0.2em] pl-1">
                            Select Access Protocol
                        </label>

                        <div className="grid grid-cols-3 gap-3">

                            {roles.map((r) => (

                                <button
                                    key={r.id}
                                    type="button"
                                    onClick={() => setRole(r.id)}
                                    className={`flex flex-col items-center gap-2 p-4 rounded-2xl border transition-all duration-300 
                                    ${role === r.id
                                            ? 'bg-[var(--accent-primary)]/20 border-[var(--accent-primary)] text-[var(--text-primary)]'
                                            : 'bg-white/5 border-[var(--border-primary)] text-[var(--text-secondary)]'
                                        }`}
                                >

                                    <r.icon size={20} />

                                    <span className="text-[9px] font-black uppercase tracking-tighter">
                                        {r.label}
                                    </span>

                                </button>

                            ))}

                        </div>

                    </div>



                    <div className="space-y-4">

                        <div className="relative">

                            <User size={18} className="absolute left-4 top-1/2 -translate-y-1/2 text-[var(--text-secondary)]" />

                            <input
                                type="text"
                                placeholder="Identity Key"
                                value={username}
                                onChange={(e) => {
                                    console.log('🔍 Input changed - Old value:', username);
                                    console.log('🔍 Input changed - New value:', e.target.value);
                                    console.log('🔍 Input changed - Input value type:', typeof e.target.value);
                                    setUsername(e.target.value);
                                }}
                                onFocus={() => console.log('🔍 Username input focused')}
                                onBlur={() => console.log('🔍 Username input blurred')}
                                className="w-full bg-white/5 border border-[var(--border-primary)] rounded-2xl py-4 pl-12 pr-4 outline-none text-[var(--text-primary)]"
                            />

                        </div>


                        <div className="relative">

                            <Lock size={18} className="absolute left-4 top-1/2 -translate-y-1/2 text-[var(--text-secondary)]" />

                            <input
                                type="password"
                                placeholder="Session Token"
                                value={password}
                                onChange={(e) => setPassword(e.target.value)}
                                className="w-full bg-white/5 border border-[var(--border-primary)] rounded-2xl py-4 pl-12 pr-4 outline-none text-[var(--text-primary)]"
                            />

                        </div>

                    </div>


                    <button
                        type="submit"
                        disabled={loading}
                        className="w-full py-4 bg-[var(--accent-primary)] rounded-2xl font-black text-white"
                    >

                        {loading ? 'Synchronizing...' : 'Synchronize Access'}

                    </button>

                </form>


                <div className="mt-8 text-center text-[10px] font-black uppercase tracking-widest">

                    <span className="text-[var(--text-secondary)]">Identity unauthorized? </span>

                    <Link to="/signup" className="text-[var(--accent-primary)]">
                        Request Credentials
                    </Link>

                </div>

            </motion.div>

        </div>

    );

};

export default LoginPage;