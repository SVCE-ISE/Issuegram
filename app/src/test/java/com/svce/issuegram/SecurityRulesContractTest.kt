package com.svce.issuegram

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SecurityRulesContractTest {

    private fun resolveProjectFile(name: String): File {
        val direct = File(name)
        if (direct.exists()) return direct
        val parent = File("..", name)
        if (parent.exists()) return parent
        error("Could not locate $name from ${File(".").absolutePath}")
    }

    @Test
    fun firestoreRules_enforceAdminAndOwnershipChecks() {
        val rules = resolveProjectFile("firestore.rules").readText()

        assertTrue("Missing isAdmin() helper", rules.contains("function isAdmin()"))
        assertTrue(
            "isAdmin() must safely default missing isAdmin field to false via .data.get('isAdmin', false)",
            rules.contains(".data.get('isAdmin', false) == true")
        )
        assertFalse(
            "isAdmin() must not directly index .data.isAdmin (crashes when field is absent on regular users)",
            rules.contains(".data.isAdmin == true")
        )
        assertTrue(
            "isIssueReporter() must safely default missing reporterId field via .data.get('reporterId', '')",
            rules.contains(".data.get('reporterId', '') == request.auth.uid")
        )
        assertTrue(
            "Users must not be able to self-escalate isAdmin",
            rules.contains("!request.resource.data.diff(resource.data).affectedKeys().hasAny(['isAdmin'])")
        )
        assertTrue(
            "Issues create must bind reporterId to request.auth.uid",
            rules.contains("request.resource.data.reporterId == request.auth.uid")
        )
        assertTrue(
            "Notifications create must be restricted to admins",
            rules.contains("allow create: if isAdmin();")
        )
        assertFalse(
            "Overly permissive user write rule must not exist",
            rules.contains("match /users/{userId} {\n      allow read: if true;\n      allow write: if request.auth != null;")
        )
        assertTrue(
            "Issue replies subcollection must be defined",
            rules.contains("match /replies/{replyId}")
        )
        assertTrue(
            "Issue replies create must restrict to admins or the issue reporter",
            rules.contains("isAdmin() || isIssueReporter(issueId)")
        )
        assertTrue(
            "Issue status updates must enforce linear forward-only locked transitions",
            rules.contains("isValidStatusTransition()") &&
                rules.contains("statusStep(request.resource.data.status) == statusStep(resource.data.status) + 1")
        )
        assertTrue(
            "Users must be allowed to delete only their own profile document during account deletion",
            rules.contains("allow delete: if isSignedIn() && request.auth.uid == userId;")
        )
        assertFalse(
            "Promoted admins must not be allowed to delete other users' documents",
            rules.contains("allow delete: if isAdmin() || (isSignedIn() && request.auth.uid == userId);")
        )
        assertTrue(
            "Only the Owner may create a user document with the isAdmin flag",
            rules.contains("(isOwner() && isValidAdminFlagCreate(request.resource.data))")
        )
        assertFalse(
            "Promoted admins must not be able to create user documents with isAdmin",
            rules.contains("(isOwner() || isAdmin()) && isValidAdminFlagCreate")
        )
        assertTrue(
            "Only the Owner may update the isAdmin flag on user documents",
            rules.contains("(isOwner() && isValidAdminFlagUpdate(request.resource.data, resource.data))")
        )
        assertFalse(
            "Promoted admins must not have unrestricted update access to user documents",
            rules.contains("(isAdmin() && (!('isAdmin' in request.resource.data) || request.resource.data.isAdmin is bool))")
        )
        val usersBlock = rules.substringAfter("match /users/{userId} {").substringBefore("\n    }")
        assertFalse(
            "match /users/{userId} must not grant any permissions to promoted isAdmin() users",
            usersBlock.contains("isAdmin()")
        )
    }

    @Test
    fun storageRules_enforceImageContentTypeAndSizeLimit() {
        val rules = resolveProjectFile("storage.rules").readText()

        assertTrue(
            "Storage rules must enforce max file size",
            rules.contains("request.resource.size <")
        )
        assertTrue(
            "Storage rules must enforce image/* contentType",
            rules.contains("request.resource.contentType.matches('image/.*')")
        )
    }
}
