import React, { createContext, useContext, useState, useEffect, useCallback } from 'react';
import { extractErrorMessage, parseJsonResponse } from '../utils/http';

export interface User {
  id: string;
  fullName: string;
  email: string;
  active?: boolean;
}

export interface OrganizationSummary {
  id: string;
  businessName: string;
  businessCategory?: string;
  country?: string;
  interfaceLanguage?: string;
  currency?: string;
  isActive?: boolean;
  currentRole?: string;
}

export interface AuthContextType {
  user: User | null;
  token: string | null;
  organizationIds: string[];
  activeOrgId: string | null;
  userOrganizations: OrganizationSummary[];
  isAuthenticated: boolean;
  isLoading: boolean;
  login: (data: { email: string; password: string }) => Promise<void>;
  register: (data: { fullName: string; email: string; password: string }) => Promise<void>;
  logout: () => Promise<void>;
  setActiveOrgId: (orgId: string) => void;
  fetchUserOrganizations: () => Promise<OrganizationSummary[]>;
}

const apiUrl = (path: string): string => {
  const base = (import.meta.env.VITE_API_BASE_URL || '').replace(/\/+$/, '');
  return `${base}${path}`;
};

const AuthContext = createContext<AuthContextType | undefined>(undefined);

export const AuthProvider: React.FC<{ children: React.ReactNode }> = ({ children }) => {
  const [user, setUser] = useState<User | null>(() => {
    const savedUser = sessionStorage.getItem('authUser');
    return savedUser ? JSON.parse(savedUser) : null;
  });
  const [token, setToken] = useState<string | null>(() => sessionStorage.getItem('authToken'));
  const [organizationIds, setOrganizationIds] = useState<string[]>(() => {
    const savedOrgs = sessionStorage.getItem('authOrgs');
    return savedOrgs ? JSON.parse(savedOrgs) : [];
  });
  const [activeOrgId, setActiveOrgIdState] = useState<string | null>(() => localStorage.getItem('orgId'));
  const [userOrganizations, setUserOrganizations] = useState<OrganizationSummary[]>([]);
  const [isLoading, setIsLoading] = useState<boolean>(true);

  const setActiveOrgId = useCallback((id: string) => {
    setActiveOrgIdState(id);
    localStorage.setItem('orgId', id);
  }, []);

  const fetchUserOrganizations = useCallback(async (): Promise<OrganizationSummary[]> => {
    const currentToken = token || sessionStorage.getItem('authToken');
    if (!currentToken) return [];

    try {
      const res = await fetch(apiUrl('/api/organizations'), {
        headers: {
          Authorization: `Bearer ${currentToken}`,
        },
        credentials: 'include',
      });
      if (res.ok) {
        const orgs = await parseJsonResponse<OrganizationSummary[]>(res, { allowEmpty: true });
        if (!Array.isArray(orgs)) {
          return [];
        }
        setUserOrganizations(orgs);
        const orgIds = orgs.map(o => o.id);
        setOrganizationIds(orgIds);
        sessionStorage.setItem('authOrgs', JSON.stringify(orgIds));

        // If activeOrgId is not valid or empty, pick the first active org
        const currentSavedOrgId = localStorage.getItem('orgId');
        if (!currentSavedOrgId || !orgIds.includes(currentSavedOrgId)) {
          if (orgs.length > 0) {
            setActiveOrgId(orgs[0].id);
          }
        }
        return orgs;
      }
    } catch {
      // Ignore network errors fetching orgs
    }
    return [];
  }, [token, setActiveOrgId]);

  // Validate session on initial mount
  useEffect(() => {
    const checkSession = async () => {
      const currentToken = sessionStorage.getItem('authToken');
      if (currentToken) {
        try {
          const res = await fetch(apiUrl('/api/auth/me'), {
            headers: {
              Authorization: `Bearer ${currentToken}`,
            },
            credentials: 'include',
          });
          if (res.ok) {
            const userData = await parseJsonResponse<User | null>(res, { allowEmpty: true });
            if (userData && userData.id) {
              setUser(userData);
              sessionStorage.setItem('authUser', JSON.stringify(userData));
            }
          } else {
            // Token expired or invalid
            sessionStorage.removeItem('authToken');
            sessionStorage.removeItem('authUser');
            sessionStorage.removeItem('authOrgs');
            setToken(null);
            setUser(null);
          }
        } catch {
          // Network issue: keep in-memory user if present
        }
      }
      setIsLoading(false);
    };

    checkSession();
  }, []);

  // Fetch organizations whenever authenticated
  useEffect(() => {
    if (user && token) {
      fetchUserOrganizations();
    }
  }, [user, token, fetchUserOrganizations]);

  const login = useCallback(async (credentials: { email: string; password: string }) => {
    const res = await fetch(apiUrl('/api/auth/login'), {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      credentials: 'include',
      body: JSON.stringify(credentials),
    });

    if (!res.ok) {
      throw new Error(await extractErrorMessage(res, 'Invalid email or password'));
    }

    const data = await parseJsonResponse<{
      token?: string;
      user?: User;
      organizationIds?: string[];
    }>(res, {
      allowEmpty: false,
      emptyErrorMessage: 'Server returned an empty response during sign in. Please verify the API configuration.',
    });
    if (!data?.token || !data?.user) {
      throw new Error('Server returned an incomplete authentication response.');
    }
    setToken(data.token);
    setUser(data.user);
    setOrganizationIds(data.organizationIds || []);

    sessionStorage.setItem('authToken', data.token);
    sessionStorage.setItem('authUser', JSON.stringify(data.user));
    sessionStorage.setItem('authOrgs', JSON.stringify(data.organizationIds || []));

    if (data.organizationIds && data.organizationIds.length > 0) {
      setActiveOrgId(data.organizationIds[0]);
    }
  }, [setActiveOrgId]);

  const register = useCallback(async (registrationData: { fullName: string; email: string; password: string }) => {
    const res = await fetch(apiUrl('/api/auth/register'), {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      credentials: 'include',
      body: JSON.stringify(registrationData),
    });

    if (!res.ok) {
      throw new Error(await extractErrorMessage(res, 'Registration failed'));
    }

    const data = await parseJsonResponse<{
      token?: string;
      user?: User;
      organizationIds?: string[];
    }>(res, {
      allowEmpty: false,
      emptyErrorMessage: 'Server returned an empty response during registration. Please verify the API configuration.',
    });
    if (!data?.token || !data?.user) {
      throw new Error('Server returned an incomplete registration response.');
    }
    setToken(data.token);
    setUser(data.user);
    setOrganizationIds(data.organizationIds || []);

    sessionStorage.setItem('authToken', data.token);
    sessionStorage.setItem('authUser', JSON.stringify(data.user));
    sessionStorage.setItem('authOrgs', JSON.stringify(data.organizationIds || []));
  }, []);

  const logout = useCallback(async () => {
    try {
      await fetch(apiUrl('/api/auth/logout'), { method: 'POST', credentials: 'include' });
    } catch {
      // Ignore network errors on logout
    }

    setToken(null);
    setUser(null);
    setOrganizationIds([]);
    setUserOrganizations([]);
    sessionStorage.removeItem('authToken');
    sessionStorage.removeItem('authUser');
    sessionStorage.removeItem('authOrgs');
    localStorage.removeItem('orgId');
    setActiveOrgIdState(null);
  }, []);

  const value: AuthContextType = {
    user,
    token,
    organizationIds,
    activeOrgId,
    userOrganizations,
    isAuthenticated: !!user && !!token,
    isLoading,
    login,
    register,
    logout,
    setActiveOrgId,
    fetchUserOrganizations,
  };

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
};

export const useAuth = (): AuthContextType => {
  const context = useContext(AuthContext);
  if (!context) {
    throw new Error('useAuth must be used within an AuthProvider');
  }
  return context;
};
