package com.svce.issuegram.util

import com.svce.issuegram.data.model.IssueStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SystemNotificationHelperTest {

    @Test
    fun `status update notification is concise without redundant app name or repeated status`() {
        val content = SystemNotificationHelper.formatNotificationContent(
            ticketId = "#IG-E8DF99",
            issueTitle = "Broken streetlight near Block B",
            status = IssueStatus.Acknowledged,
            statusHeading = "Report Acknowledged",
            defaultBody = "Your report was updated",
            defaultReplyTitle = "New reply",
            milestoneTitle = "Status updated: Acknowledged by Authority",
            kind = "Status"
        )

        assertFalse(content.isReply)
        assertEquals("Report Acknowledged", content.title)
        assertEquals("Broken streetlight near Block B", content.body)
        assertEquals("#IG-E8DF99", content.subText)
    }

    @Test
    fun `status update falls back to cleaned message when issue title is blank`() {
        val content = SystemNotificationHelper.formatNotificationContent(
            ticketId = "IG-E8DF99",
            issueTitle = "IG-E8DF99",
            status = IssueStatus.Resolved,
            statusHeading = "Report Resolved",
            defaultBody = "Your report was updated",
            defaultReplyTitle = "New reply",
            milestoneTitle = "Status updated: Marked as resolved",
            kind = "Status"
        )

        assertEquals("Report Resolved", content.title)
        assertEquals("Marked as resolved", content.body)
        assertEquals("#IG-E8DF99", content.subText)
    }

    @Test
    fun `chat reply uses sender name as title and strips duplicate prefix from body`() {
        val content = SystemNotificationHelper.formatNotificationContent(
            ticketId = "IG-E8DF99",
            issueTitle = "Broken streetlight near Block B",
            status = IssueStatus.Acknowledged,
            statusHeading = "Report Acknowledged",
            defaultBody = "Your report was updated",
            defaultReplyTitle = "New reply",
            milestoneTitle = "Praveen: ok your issue is acknowledged",
            kind = "Reply",
            senderName = "Praveen"
        )

        assertTrue(content.isReply)
        assertEquals("Praveen", content.title)
        assertEquals("ok your issue is acknowledged", content.body)
        assertEquals("#IG-E8DF99", content.subText)
    }

    @Test
    fun `legacy chat reply without explicit senderName splits sender and body cleanly`() {
        val content = SystemNotificationHelper.formatNotificationContent(
            ticketId = "IG-E8DF99",
            issueTitle = "Broken streetlight near Block B",
            status = IssueStatus.Acknowledged,
            statusHeading = "Report Acknowledged",
            defaultBody = "Your report was updated",
            defaultReplyTitle = "New reply",
            milestoneTitle = "Praveen: ok your issue is acknowledged",
            kind = "Reply",
            senderName = null
        )

        assertTrue(content.isReply)
        assertEquals("Praveen", content.title)
        assertEquals("ok your issue is acknowledged", content.body)
        assertEquals("#IG-E8DF99", content.subText)
    }
}
