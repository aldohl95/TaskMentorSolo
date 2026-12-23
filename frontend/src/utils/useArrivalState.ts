import { useEffect, useState } from 'react';
import { useLocation, useNavigate } from 'react-router-dom';

export default function useArrivalState<T>(): Partial<T> {
  const navigate = useNavigate();
  const location = useLocation();
  const [arrival] = useState(() => (location.state ?? {}) as Partial<T>);
  useEffect(() => {
    if (location.state && window.location.pathname === location.pathname) navigate(location.pathname, { replace: true, state: null });
  }, [location, navigate]);
  return arrival;
}
