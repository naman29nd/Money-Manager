package com.autoflow.moneymanager.data.backup

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import androidx.room.withTransaction
import com.autoflow.moneymanager.data.local.CurrencyOption
import com.autoflow.moneymanager.data.local.MoneyManagerDatabase
import com.autoflow.moneymanager.data.local.SUPPORTED_CURRENCIES
import com.autoflow.moneymanager.data.local.SettingsManager
import com.autoflow.moneymanager.data.local.entity.AccountEntity
import com.autoflow.moneymanager.data.local.entity.AccountType
import com.autoflow.moneymanager.data.local.entity.BudgetEntity
import com.autoflow.moneymanager.data.local.entity.CategoryEntity
import com.autoflow.moneymanager.data.local.entity.NoteEntity
import com.autoflow.moneymanager.data.local.entity.TagEntity
import com.autoflow.moneymanager.data.local.entity.TransactionEntity
import com.autoflow.moneymanager.data.local.entity.TransactionType
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale

data class MmbakImportResult(
    val accountsImported: Int,
    val categoriesImported: Int,
    val transactionsImported: Int,
    val notesImported: Int,
    val currencyIso: String,
    val currencySymbol: String
)

object RealbyteMmbakImporter {

    private val PIE_PALETTE = listOf(
        0xFFFF603BL, // Coral Red
        0xFF1F88FFL, // Blue
        0xFFF5A623L, // Amber
        0xFF27AE60L, // Emerald
        0xFF9B59B6L, // Purple
        0xFF16A085L, // Teal
        0xFFE84393L, // Pink
        0xFF2980B9L, // Cobalt
        0xFFE67E22L, // Orange
        0xFF8E6E53L, // Brown
        0xFFFF7675L, // Salmon
        0xFF00ACC1L, // Cyan
        0xFF7CB342L, // Lime
        0xFF5C6BC0L, // Indigo
        0xFF8D6E63L, // Taupe
        0xFF78909CL  // Slate
    )

    suspend fun importFromUri(
        context: Context,
        uri: Uri,
        roomDb: MoneyManagerDatabase,
        settingsManager: SettingsManager
    ): MmbakImportResult {
        val tempFile = File(context.cacheDir, "import_realbyte_temp.mmbak")
        var sqlite: SQLiteDatabase? = null
        try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                tempFile.outputStream().use { output -> input.copyTo(output) }
            } ?: error("Cannot open selected backup file.")

            val headerBytes = ByteArray(16)
            tempFile.inputStream().use { it.read(headerBytes) }
            val header = String(headerBytes, Charsets.US_ASCII)
            require(header.startsWith("SQLite format 3")) {
                "Selected file is not an unencrypted Money Manager (.mmbak) SQLite backup."
            }

            sqlite = SQLiteDatabase.openDatabase(tempFile.absolutePath, null, SQLiteDatabase.OPEN_READONLY)
            return importSqliteDatabase(sqlite, roomDb, settingsManager)
        } finally {
            sqlite?.close()
            tempFile.delete()
        }
    }

    private suspend fun importSqliteDatabase(
        sqlite: SQLiteDatabase,
        roomDb: MoneyManagerDatabase,
        settingsManager: SettingsManager
    ): MmbakImportResult {
        var detectedIso = "INR"
        var detectedSymbol = "₹"
        var detectedName = "Indian Rupee"
        var detectedDecimals = 2
        var symbolLeft = true

        // 1. Read Main Currency
        sqlite.rawQuery(
            "SELECT ISO, NAME, SYMBOL, DECIMAL_POINT, SYMBOL_POSITION FROM CURRENCY WHERE IS_MAIN_CURRENCY = 1 AND (IS_DEL IS NULL OR IS_DEL != 1) LIMIT 1",
            null
        ).use { c ->
            if (c.moveToFirst()) {
                detectedIso = c.getString(0)?.takeIf { it.isNotBlank() } ?: detectedIso
                detectedName = c.getString(1)?.takeIf { it.isNotBlank() } ?: detectedName
                detectedSymbol = c.getString(2)?.takeIf { it.isNotBlank() } ?: detectedSymbol
                detectedDecimals = c.getInt(3).coerceIn(0, 4)
                val pos = c.getString(4)?.uppercase() ?: "L"
                symbolLeft = pos != "R" && pos != "RIGHT"
            }
        }

        // 2. Read ASSETGROUP map (uid -> Pair(groupName, groupTypeInt))
        val groupMap = mutableMapOf<String, Pair<String, Int>>()
        sqlite.rawQuery(
            "SELECT uid, ACC_GROUP_NAME, TYPE FROM ASSETGROUP",
            null
        ).use { c ->
            while (c.moveToNext()) {
                val uid = c.getString(0) ?: continue
                val gName = stripEmojis(c.getString(1).orEmpty()).ifBlank { "Accounts" }
                val gType = c.getInt(2)
                groupMap[uid] = gName to gType
            }
        }

        // 3. Read ASSETS rows
        data class RawAsset(
            val uid: String,
            val name: String,
            val groupName: String,
            val groupTypeInt: Int,
            val settleDay: Int?,
            val payDay: Int?,
            val isHidden: Boolean,
            val isTransExpense: Boolean,
            val orderSeq: Int
        )

        val rawAssets = mutableListOf<RawAsset>()
        sqlite.rawQuery(
            "SELECT uid, NIC_NAME, groupUid, CARD_DAY_FIN, CARD_DAY_PAY, ZDATA, IS_TRANS_EXPENSE, ORDERSEQ FROM ASSETS ORDER BY ORDERSEQ ASC, ID ASC",
            null
        ).use { c ->
            while (c.moveToNext()) {
                val uid = c.getString(0) ?: continue
                val rawName = stripEmojis(c.getString(1).orEmpty())
                val groupUid = c.getString(2).orEmpty()
                val gInfo = groupMap[groupUid]
                val gName = gInfo?.first ?: "Accounts"
                val gTypeInt = gInfo?.second ?: 1
                val displayName = rawName.ifBlank { gName }
                val settle = c.getString(3)?.toIntOrNull()?.coerceIn(1, 31)
                val pay = c.getString(4)?.toIntOrNull()?.coerceIn(1, 31)
                val isHidden = c.getString(5) == "1"
                val isTransExp = c.getInt(6) == 1
                val seq = c.getInt(7)
                rawAssets.add(RawAsset(uid, displayName, gName, gTypeInt, settle, pay, isHidden, isTransExp, seq))
            }
        }

        // 4. Read ZCATEGORY rows
        data class RawCat(
            val uid: String,
            val name: String,
            val typeInt: Int, // 0=Income, 1=Expense
            val status: Int,  // 2=Subcategory
            val pUid: String?,
            val orderSeq: Int,
            val isDeleted: Boolean
        )

        val rawCats = mutableListOf<RawCat>()
        sqlite.rawQuery(
            "SELECT uid, NAME, TYPE, STATUS, pUid, ORDERSEQ, C_IS_DEL FROM ZCATEGORY ORDER BY C_IS_DEL ASC, ORDERSEQ ASC, ID ASC",
            null
        ).use { c ->
            while (c.moveToNext()) {
                val uid = c.getString(0) ?: continue
                val cleanName = stripEmojis(c.getString(1).orEmpty()).ifBlank { "Other" }
                val typeInt = c.getInt(2)
                val status = c.getInt(3)
                val pUid = c.getString(4)?.takeIf { it.isNotBlank() && it != "0" }
                val seq = c.getInt(5)
                val isDel = c.getInt(6) == 1
                rawCats.add(RawCat(uid, cleanName, typeInt, status, pUid, seq, isDel))
            }
        }

        // 5. Read TAG & TX_TAG mapping
        val tagNameByUid = mutableMapOf<String, String>()
        val tagNamesList = mutableListOf<String>()
        runCatching {
            sqlite.rawQuery("SELECT uid, name FROM TAG WHERE isDel IS NULL OR isDel != 1 ORDER BY orderSeq ASC", null).use { c ->
                while (c.moveToNext()) {
                    val uid = c.getString(0) ?: continue
                    val name = stripEmojis(c.getString(1).orEmpty())
                    if (name.isNotBlank()) {
                        tagNameByUid[uid] = name
                        tagNamesList.add(name)
                    }
                }
            }
        }

        val tagsByTxUid = mutableMapOf<String, MutableList<String>>()
        runCatching {
            sqlite.rawQuery("SELECT txUid, tagUid FROM TX_TAG WHERE isDel IS NULL OR isDel != 1", null).use { c ->
                while (c.moveToNext()) {
                    val txUid = c.getString(0) ?: continue
                    val tagUid = c.getString(1) ?: continue
                    val tagName = tagNameByUid[tagUid] ?: continue
                    tagsByTxUid.getOrPut(txUid) { mutableListOf() }.add(tagName)
                }
            }
        }

        // 6. Read INOUTCOME rows
        data class RawTx(
            val uid: String,
            val doType: String,
            val assetUid: String,
            val toAssetUid: String?,
            val ctgUid: String,
            val amount: Double,
            val timestamp: Long,
            val note: String,
            val description: String,
            val fallbackAssetName: String,
            val fallbackCatName: String
        )

        val rawTxs = mutableListOf<RawTx>()
        val wDateFmt = SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH)
        sqlite.rawQuery(
            """
            SELECT uid, DO_TYPE, assetUid, toAssetUid, ctgUid, ZMONEY, AMOUNT_ACCOUNT,
                   ZDATE, WDATE, ZCONTENT, ZDATA, ASSET_NIC, CATEGORY_NAME
            FROM INOUTCOME
            WHERE IS_DEL IS NULL OR IS_DEL != 1
            ORDER BY CAST(ZDATE AS INTEGER) DESC
            """.trimIndent(),
            null
        ).use { c ->
            while (c.moveToNext()) {
                val uid = c.getString(0).orEmpty()
                val doType = c.getString(1).orEmpty()
                val assetUid = c.getString(2).orEmpty()
                val toAssetUid = c.getString(3)?.takeIf { it.isNotBlank() }
                val ctgUid = c.getString(4).orEmpty()
                val zmoney = c.getString(5)?.toDoubleOrNull()
                val amtAcc = c.getDouble(6)
                val amount = zmoney ?: amtAcc
                val zdate = c.getString(7)?.toLongOrNull()
                val wdate = c.getString(8).orEmpty()
                val ts = zdate ?: runCatching { wDateFmt.parse(wdate)?.time }.getOrNull() ?: System.currentTimeMillis()
                val note = c.getString(9).orEmpty()
                val desc = c.getString(10).orEmpty()
                val assetNic = stripEmojis(c.getString(11).orEmpty())
                val catName = stripEmojis(c.getString(12).orEmpty())

                rawTxs.add(RawTx(uid, doType, assetUid, toAssetUid, ctgUid, amount, ts, note, desc, assetNic, catName))
            }
        }

        // 7. Read MEMO rows
        val rawNotes = mutableListOf<NoteEntity>()
        runCatching {
            sqlite.rawQuery(
                "SELECT title, content, memoTime, pinned, utime FROM MEMO WHERE isDel IS NULL OR isDel != 1",
                null
            ).use { c ->
                while (c.moveToNext()) {
                    val t = c.getString(0).orEmpty()
                    val body = c.getString(1).orEmpty()
                    val mTime = c.getDouble(2).toLong().takeIf { it > 0L } ?: System.currentTimeMillis()
                    val pin = c.getInt(3) == 1
                    val uTime = c.getDouble(4).toLong().takeIf { it > 0L } ?: mTime
                    if (t.isNotBlank() || body.isNotBlank()) {
                        rawNotes.add(NoteEntity(title = t, content = body, isPinned = pin, timestamp = mTime, updatedAt = uTime))
                    }
                }
            }
        }

        var importedAccCount = 0
        var importedCatCount = 0
        var importedTxCount = 0

        roomDb.withTransaction {
            val accDao = roomDb.accountDao()
            val catDao = roomDb.categoryDao()
            val txDao = roomDb.transactionDao()
            val budgetDao = roomDb.budgetDao()
            val noteDao = roomDb.noteDao()
            val tagDao = roomDb.tagDao()

            txDao.deleteAll()
            budgetDao.deleteAll()
            noteDao.deleteAll()
            tagDao.deleteAll()
            roomDb.merchantRuleDao().deleteAll()
            accDao.deleteAll()
            catDao.deleteAll()

            // Insert Accounts
            val accountIdByUid = mutableMapOf<String, Long>()
            val accountIdByName = mutableMapOf<String, Long>()
            val initialBalanceByAccId = mutableMapOf<Long, Double>()
            val computedBalanceByAccId = mutableMapOf<Long, Double>()

            var assignedDefault = false
            rawAssets.forEach { ra ->
                val accType = mapGroupTypeToAccountType(ra.groupTypeInt, ra.groupName)
                val makeDefault = !assignedDefault && !ra.isHidden
                if (makeDefault) assignedDefault = true
                val insertedId = accDao.insert(
                    AccountEntity(
                        name = ra.name,
                        type = accType,
                        balance = 0.0,
                        initialAmount = 0.0,
                        currency = detectedSymbol,
                        isDefault = makeDefault,
                        includeInTotals = true,
                        isHidden = ra.isHidden,
                        settlementDay = ra.settleDay,
                        paymentDay = ra.payDay,
                        groupName = ra.groupName,
                        orderSeq = ra.orderSeq
                    )
                )
                accountIdByUid[ra.uid] = insertedId
                accountIdByName[ra.name.lowercase()] = insertedId
                initialBalanceByAccId[insertedId] = 0.0
                computedBalanceByAccId[insertedId] = 0.0
                importedAccCount++
            }

            if (accountIdByUid.isEmpty()) {
                val cashId = accDao.insert(
                    AccountEntity(name = "Cash", type = AccountType.CASH, groupName = "Cash", currency = detectedSymbol, isDefault = true, orderSeq = 1)
                )
                accountIdByUid["11"] = cashId
                initialBalanceByAccId[cashId] = 0.0
                computedBalanceByAccId[cashId] = 0.0
                importedAccCount = 1
            }

            // Insert Categories & Subcategories (only active or referenced by transactions)
            val referencedCatUids = rawTxs.map { it.ctgUid }.toSet()
            val referencedParentUids = rawCats
                .filter { it.status == 2 && it.pUid != null && it.uid in referencedCatUids }
                .mapNotNull { it.pUid }
                .toSet()
            val mainCats = rawCats.filter {
                it.status != 2 && (!it.isDeleted || it.uid in referencedCatUids || it.uid in referencedParentUids)
            }
            val subCats = rawCats.filter {
                it.status == 2 && it.pUid != null && (!it.isDeleted || it.uid in referencedCatUids)
            }

            val catIdByUid = mutableMapOf<String, Long>()
            val subCatMappingByUid = mutableMapOf<String, Pair<Long, String>>() // subUid -> (parentRoomId, subName)

            var expColorIdx = 0
            var incColorIdx = 0
            mainCats.forEach { rc ->
                val txType = if (rc.typeInt == 0) TransactionType.INCOME else TransactionType.EXPENSE
                val color = if (txType == TransactionType.INCOME) {
                    PIE_PALETTE[(incColorIdx++ + 3) % PIE_PALETTE.size]
                } else {
                    PIE_PALETTE[(expColorIdx++) % PIE_PALETTE.size]
                }
                val cid = catDao.insert(
                    CategoryEntity(
                        name = rc.name,
                        icon = "",
                        type = txType,
                        parentId = null,
                        orderSeq = rc.orderSeq,
                        colorHex = color
                    )
                )
                catIdByUid[rc.uid] = cid
                importedCatCount++
            }

            subCats.forEach { sub ->
                val parentId = catIdByUid[sub.pUid] ?: return@forEach
                val txType = if (sub.typeInt == 0) TransactionType.INCOME else TransactionType.EXPENSE
                catDao.insert(
                    CategoryEntity(
                        name = sub.name,
                        icon = "",
                        type = txType,
                        parentId = parentId,
                        orderSeq = sub.orderSeq,
                        colorHex = PIE_PALETTE.first()
                    )
                )
                subCatMappingByUid[sub.uid] = parentId to sub.name
                importedCatCount++
            }

            val allImportedCats = catDao.getAllCategories()
            val fallbackExpenseCatId = allImportedCats
                .firstOrNull { it.type == TransactionType.EXPENSE && it.parentId == null && it.name.equals("Other", ignoreCase = true) }
                ?: allImportedCats.firstOrNull { it.type == TransactionType.EXPENSE && it.parentId == null }
                ?: catDao.insert(CategoryEntity(name = "Other", icon = "", type = TransactionType.EXPENSE, orderSeq = 999, colorHex = 0xFF7F8C8D)).let { id ->
                    CategoryEntity(id = id, name = "Other", icon = "", type = TransactionType.EXPENSE)
                }

            val fallbackIncomeCatId = allImportedCats
                .firstOrNull { it.type == TransactionType.INCOME && it.parentId == null && it.name.equals("Other", ignoreCase = true) }
                ?: allImportedCats.firstOrNull { it.type == TransactionType.INCOME && it.parentId == null }
                ?: catDao.insert(CategoryEntity(name = "Other", icon = "", type = TransactionType.INCOME, orderSeq = 999, colorHex = 0xFF8D8D8D)).let { id ->
                    CategoryEntity(id = id, name = "Other", icon = "", type = TransactionType.INCOME)
                }

            val fallbackAccountId = accountIdByUid.values.first()

            // Tags
            tagNamesList.forEachIndexed { idx, tagName ->
                tagDao.insert(TagEntity(name = tagName, orderSeq = idx + 1))
            }

            // Insert Transactions cleanly
            val batchTxs = mutableListOf<TransactionEntity>()
            rawTxs.forEach { rt ->
                val accId = accountIdByUid[rt.assetUid]
                    ?: accountIdByName[rt.fallbackAssetName.lowercase()]
                    ?: fallbackAccountId

                when (rt.doType) {
                    "0" -> {
                        val subMatch = subCatMappingByUid[rt.ctgUid]
                        val catId = subMatch?.first ?: catIdByUid[rt.ctgUid] ?: fallbackIncomeCatId.id
                        val subName = subMatch?.second
                        val tagStr = tagsByTxUid[rt.uid]?.joinToString(", ") ?: ""
                        batchTxs.add(
                            TransactionEntity(
                                type = TransactionType.INCOME,
                                amount = rt.amount,
                                accountId = accId,
                                categoryId = catId,
                                subcategoryName = subName,
                                payee = rt.note,
                                note = rt.note,
                                description = rt.description,
                                tags = tagStr,
                                timestamp = rt.timestamp,
                                currencySymbol = detectedSymbol,
                                isConfirmed = true
                            )
                        )
                        computedBalanceByAccId[accId] = (computedBalanceByAccId[accId] ?: 0.0) + rt.amount
                    }
                    "1" -> {
                        val subMatch = subCatMappingByUid[rt.ctgUid]
                        val catId = subMatch?.first ?: catIdByUid[rt.ctgUid] ?: fallbackExpenseCatId.id
                        val subName = subMatch?.second
                        val tagStr = tagsByTxUid[rt.uid]?.joinToString(", ") ?: ""
                        batchTxs.add(
                            TransactionEntity(
                                type = TransactionType.EXPENSE,
                                amount = rt.amount,
                                accountId = accId,
                                categoryId = catId,
                                subcategoryName = subName,
                                payee = rt.note,
                                note = rt.note,
                                description = rt.description,
                                tags = tagStr,
                                timestamp = rt.timestamp,
                                currencySymbol = detectedSymbol,
                                isConfirmed = true
                            )
                        )
                        computedBalanceByAccId[accId] = (computedBalanceByAccId[accId] ?: 0.0) - rt.amount
                    }
                    "3" -> {
                        // Transfer OUT row paired with DO_TYPE=4; import only once
                        // Skip rows whose source or destination account is missing/unmapped to avoid touching an unrelated account
                        val fromAccId = accountIdByUid[rt.assetUid]
                            ?: accountIdByName[rt.fallbackAssetName.lowercase()]
                            ?: return@forEach
                        val toAccId = rt.toAssetUid?.let {
                            accountIdByUid[it] ?: accountIdByName[it.lowercase()]
                        } ?: return@forEach
                        val tagStr = tagsByTxUid[rt.uid]?.joinToString(", ") ?: ""
                        batchTxs.add(
                            TransactionEntity(
                                type = TransactionType.TRANSFER,
                                amount = rt.amount,
                                accountId = fromAccId,
                                toAccountId = toAccId,
                                categoryId = fallbackExpenseCatId.id,
                                payee = rt.note,
                                note = rt.note,
                                description = rt.description,
                                tags = tagStr,
                                timestamp = rt.timestamp,
                                currencySymbol = detectedSymbol,
                                isConfirmed = true
                            )
                        )
                        computedBalanceByAccId[fromAccId] = (computedBalanceByAccId[fromAccId] ?: 0.0) - rt.amount
                        computedBalanceByAccId[toAccId] = (computedBalanceByAccId[toAccId] ?: 0.0) + rt.amount
                    }
                    "4" -> {
                        // Mirror twin of DO_TYPE=3: skip to avoid double counting
                    }
                    "7" -> {
                        // Account reconciliation / balance credit adjustment
                        initialBalanceByAccId[accId] = (initialBalanceByAccId[accId] ?: 0.0) + rt.amount
                        computedBalanceByAccId[accId] = (computedBalanceByAccId[accId] ?: 0.0) + rt.amount
                    }
                    "8" -> {
                        // Account reconciliation / balance debit adjustment
                        initialBalanceByAccId[accId] = (initialBalanceByAccId[accId] ?: 0.0) - rt.amount
                        computedBalanceByAccId[accId] = (computedBalanceByAccId[accId] ?: 0.0) - rt.amount
                    }
                }
            }

            if (batchTxs.isNotEmpty()) {
                txDao.insertAll(batchTxs)
                importedTxCount = batchTxs.size
            }

            // Apply final computed balances onto each account
            accDao.getAllAccounts().forEach { acc ->
                val bal = computedBalanceByAccId[acc.id] ?: 0.0
                val initBal = initialBalanceByAccId[acc.id] ?: 0.0
                accDao.update(acc.copy(balance = bal, initialAmount = initBal))
            }

            rawNotes.forEach { n -> noteDao.upsert(n) }
        }

        val knownCurrency = SUPPORTED_CURRENCIES.firstOrNull { it.iso.equals(detectedIso, ignoreCase = true) }
        settingsManager.setCurrency(
            knownCurrency ?: CurrencyOption(
                iso = detectedIso,
                name = detectedName,
                symbol = detectedSymbol,
                symbolLeft = symbolLeft,
                decimals = detectedDecimals
            )
        )

        return MmbakImportResult(
            accountsImported = importedAccCount,
            categoriesImported = importedCatCount,
            transactionsImported = importedTxCount,
            notesImported = rawNotes.size,
            currencyIso = detectedIso,
            currencySymbol = detectedSymbol
        )
    }

    private fun mapGroupTypeToAccountType(groupType: Int, groupName: String): AccountType {
        return when (groupType) {
            11 -> AccountType.CASH
            2 -> AccountType.CARD
            3 -> AccountType.DEBIT
            5, 9 -> AccountType.LIABILITY
            6 -> AccountType.WALLET
            else -> when {
                groupName.contains("Card", ignoreCase = true) && !groupName.contains("Debit", ignoreCase = true) -> AccountType.CARD
                groupName.contains("Loan", ignoreCase = true) || groupName.contains("Overdraft", ignoreCase = true) -> AccountType.LIABILITY
                groupName.contains("Cash", ignoreCase = true) -> AccountType.CASH
                else -> AccountType.BANK
            }
        }
    }

    fun stripEmojis(input: String): String {
        if (input.isBlank()) return ""
        val sb = StringBuilder()
        var i = 0
        while (i < input.length) {
            val cp = input.codePointAt(i)
            val charCount = Character.charCount(cp)
            val isEmojiOrVariation = cp in 0x1F000..0x1FAFF ||
                cp in 0x2600..0x27BF ||
                cp in 0xFE00..0xFE0F ||
                cp == 0x200D
            if (!isEmojiOrVariation) {
                sb.appendCodePoint(cp)
            }
            i += charCount
        }
        return sb.toString().trim().replace(Regex("\\s{2,}"), " ")
    }
}
