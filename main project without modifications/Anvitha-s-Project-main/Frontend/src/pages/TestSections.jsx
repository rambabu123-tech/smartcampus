// src/pages/TestSections.jsx
import React, { useState } from 'react';
import axios from 'axios';

const TestSections = () => {
  const [sections, setSections] = useState(null);
  const [error, setError] = useState(null);
  const [loading, setLoading] = useState(false);

  const fetchSections = async () => {
    setLoading(true);
    setError(null);
    try {
      const res = await axios.get('http://localhost:8080/api/sections');
      setSections(res.data);
    } catch (err) {
      setError(err.message || 'Error fetching sections');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div style={{ padding: 32 }}>
      <h2>Test /sections Endpoint</h2>
      <button onClick={fetchSections} disabled={loading} style={{ marginBottom: 16 }}>
        {loading ? 'Loading...' : 'Fetch Sections'}
      </button>
      {error && <div style={{ color: 'red' }}>Error: {error}</div>}
      {sections && (
        <pre style={{ background: '#222', color: '#fff', padding: 16, borderRadius: 8 }}>
          {JSON.stringify(sections, null, 2)}
        </pre>
      )}
    </div>
  );
};

export default TestSections;
