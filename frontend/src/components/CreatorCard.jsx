import React, { useState } from 'react';
import { ExternalLink } from 'lucide-react';
import { CREATOR_INFO } from '../config/creator';

export function CreatorCard({ compact = false }) {
  const [imgFailed, setImgFailed] = useState(false);

  return (
    <div className={`creator-card ${compact ? 'compact' : ''}`}>
      <div className="creator-avatar-wrap">
        {!imgFailed ? (
          <img
            src={CREATOR_INFO.avatarPath}
            alt={CREATOR_INFO.name}
            className="creator-avatar"
            onError={() => setImgFailed(true)}
          />
        ) : (
          <div className="creator-avatar-fallback" aria-label={CREATOR_INFO.name}>
            AG
          </div>
        )}
      </div>
      <div className="creator-meta">
        <div className="creator-role">{CREATOR_INFO.roleLabel}</div>
        <div className="creator-name">{CREATOR_INFO.developerLine}</div>
        <a
          href={CREATOR_INFO.linkedinUrl}
          target="_blank"
          rel="noopener noreferrer"
          className="creator-link"
        >
          LinkedIn Profile <ExternalLink size={12} />
        </a>
      </div>
    </div>
  );
}
