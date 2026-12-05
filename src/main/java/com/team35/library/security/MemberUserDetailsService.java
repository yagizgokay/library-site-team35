package com.team35.library.security;

import com.team35.library.domain.Member;
import com.team35.library.repo.MemberRepository;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Loads the account for sign-in from the members table; the role becomes ROLE_MEMBER or ROLE_LIBRARIAN. */
@Service
public class MemberUserDetailsService implements UserDetailsService {

    private final MemberRepository members;

    public MemberUserDetailsService(MemberRepository members) {
        this.members = members;
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String username) {
        Member member = members.findByUsername(username)
                .filter(m -> m.getPasswordHash() != null)
                .orElseThrow(() -> new UsernameNotFoundException("No account that can sign in: " + username));
        return User.withUsername(member.getUsername())
                .password(member.getPasswordHash())
                .roles(member.getRole().name())
                .build();
    }
}
