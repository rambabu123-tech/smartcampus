// test/sectionsApi.test.js
// Test script for /sections endpoint using axios and Jest

const axios = require('axios');

describe('/sections API endpoint', () => {
  const baseUrl = 'http://localhost:8080/api';

  it('should return an array of sections with expected fields', async () => {
    const response = await axios.get(`${baseUrl}/sections`);
    expect(response.status).toBe(200);
    expect(Array.isArray(response.data)).toBe(true);
    expect(response.data.length).toBeGreaterThan(0);
    response.data.forEach(section => {
      expect(section).toHaveProperty('id');
      expect(section).toHaveProperty('name');
      expect(section).toHaveProperty('branch');
      expect(section).toHaveProperty('year');
      expect(section).toHaveProperty('semester');
      expect(section).toHaveProperty('academicYear');
      expect(section).toHaveProperty('classRoom');
      expect(section).toHaveProperty('maxCapacity');
      expect(section).toHaveProperty('classTeacherId');
    });
  });
});
